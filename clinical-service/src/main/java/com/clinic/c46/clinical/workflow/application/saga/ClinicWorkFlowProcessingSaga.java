package com.clinic.c46.clinical.workflow.application.saga;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.clinical.examination.domain.command.CompleteExaminationCommand;
import com.clinic.c46.clinical.examination.domain.command.CreateExaminationCommand;
import com.clinic.c46.clinical.contract.event.ExaminationCompletedEvent;
import com.clinic.c46.clinical.contract.event.ExaminationCreatedEvent;
import com.clinic.c46.clinical.contract.event.MedicalFormBillingRequestedEvent;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.workflow.application.port.out.AppointmentLookup;
import com.clinic.c46.clinical.contract.query.GetQueueSizeQuery;
import com.clinic.c46.clinical.workflow.application.dto.ServiceRepDto;
import com.clinic.c46.clinical.workflow.application.query.GetAllServicesOfPackagesQuery;
import com.clinic.c46.clinical.workflow.application.port.out.WebSocketNotifier;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemAggregate;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import com.clinic.c46.clinical.workflow.domain.command.CompleteMedicalFormCommand;
import com.clinic.c46.clinical.workflow.domain.command.CreateQueueItemCommand;
import com.clinic.c46.clinical.workflow.domain.event.ClinicWorkFlowFailedEvent;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCreatedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCreatedEvent;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

/**
 * Orchestrates one medical form: create invoice -> create examination -> push each service
 * through the queue -> payment -> done.
 *
 * <p>Every failure path must be bounded and observable: queue-item retries are capped at
 * {@link #MAX_QUEUE_ITEM_RETRY}, the whole workflow has {@link #WORKFLOW_TIMEOUT}, and giving up
 * emits {@link ClinicWorkFlowFailedEvent}. Without those a failed command only logs and the form
 * hangs forever while the patient waits.
 */
@Saga
@Slf4j
@NoArgsConstructor
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@ProcessingGroup("ClinicWorkFlowProcessingSagaProcessor")
public class ClinicWorkFlowProcessingSaga {

    /** Max attempts to create a queue item. */
    public static final int MAX_QUEUE_ITEM_RETRY = 3;
    /** Overall budget for the workflow before it is declared failed. */
    public static final Duration WORKFLOW_TIMEOUT = Duration.ofHours(8);

    private static final String QUEUE_ITEM_DEADLINE = "queue-item-timeout";
    private static final String WORKFLOW_DEADLINE = "clinic-workflow-timeout";
    private static final Duration QUEUE_ITEM_RETRY_INTERVAL = Duration.ofMinutes(5);

    @Autowired
    @JsonIgnore
    private transient CommandGateway commandGateway;
    @Autowired
    @JsonIgnore
    private transient QueryGateway queryGateway;
    @Autowired
    @JsonIgnore
    private transient WebSocketNotifier wSNotifier;
    @Autowired
    @JsonIgnore
    private transient DeadlineManager deadlineManager;
    @Autowired
    @JsonIgnore
    private transient EventGateway eventGateway;
    @Autowired
    @JsonIgnore
    private transient AppointmentLookup appointmentLookup;

    private String medicalFormId;
    private String patientId;
    private String examinationId;
    private String createdByStaffId;
    private String queueItemProcessingId;
    // TRONG PHẦN KHAI BÁO BIẾN
    private PriorityQueue<ServiceRepDto> requestServiceSorted = new PriorityQueue<>();
    // KHỞI TẠO SET NÀY!
    private Set<String> completedServices = new HashSet<>();
    /** Attempts spent on the current queue item - caps the retry loop. */
    private int queueItemRetryCount = 0;
    private String workflowDeadlineId;

    private ClinicWorkFlowProcessingStateMachine stateMachine;

    @StartSaga
    @SagaEventHandler(associationProperty = "medicalFormId")
    public void on(MedicalFormCreatedEvent event) {
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.MEDICAL_FORM_CREATED;
        debugTrace(event);

        this.medicalFormId = event.medicalFormId();
        this.patientId = event.patientId();
        this.examinationId = event.examinationId();
        this.createdByStaffId = event.createdByStaffId();

        // Safety net: if a step hangs silently this deadline fails the workflow instead of
        // leaving the form stuck forever.
        this.workflowDeadlineId =
                deadlineManager.schedule(WORKFLOW_TIMEOUT, WORKFLOW_DEADLINE, this.medicalFormId);

        // Get all service requested
        List<ServiceRepDto> services;
        try {
            services = extractServicesOfAllPackages(event.packageIds());
            this.requestServiceSorted.addAll(services);
        } catch (ResourceNotFoundException e) {
            // BUSINESS error: a package with no services will never succeed on retry.
            log.warn("[ExamWorkFlowProcessingSaga] No services found for package IDs {}. Ending Saga.",
                    event.packageIds());
            failWorkflow("NO_SERVICES_IN_PACKAGES", e.getMessage());
            return;
        }

        // Find appointment by patientId and today's date to get snapshotPrice
        BigDecimal snapshotPrice = null;
        try {
            var appointmentOpt = appointmentLookup.findByPatientAndDate(this.patientId, LocalDate.now());

            if (appointmentOpt.isPresent()) {
                snapshotPrice = appointmentOpt.get().getSnapshotPrice();
                log.info("[ClinicWorkFlowProcessingSaga] Found appointment for patientId: {} on date: {}, snapshotPrice: {}",
                        this.patientId, LocalDate.now(), snapshotPrice);
            } else {
                log.warn("[ClinicWorkFlowProcessingSaga] No appointment found for patientId: {} on date: {}",
                        this.patientId, LocalDate.now());
            }
        } catch (Exception e) {
            log.error("[ClinicWorkFlowProcessingSaga] Error querying appointment for patientId: {}, date: {}",
                    this.patientId, LocalDate.now(), e);
        }

        // Billing is booking's aggregate now (D4) - ask for it via event, do not command across the boundary.
        // The form's own invoiceId travels with the request: MedicalFormView.invoiceId is what the payment queue
        // looks the invoice up by, so booking must not mint a different one.
        eventGateway.publish(MedicalFormBillingRequestedEvent.builder()
                .medicalFormId(this.medicalFormId)
                .invoiceId(event.invoiceId())
                .snapshotPrice(snapshotPrice)
                .patientId(this.patientId)
                .packageIds(event.packageIds())
                .build());
        log.info("[ClinicWorkFlowProcessingSaga] Published MedicalFormBillingRequestedEvent for medicalFormId: {}",
                this.medicalFormId);
    }

    public List<ServiceRepDto> extractServicesOfAllPackages(Set<String> packageIds) throws ResourceNotFoundException {
        log.warn(" ++++++++++ Extracting services for package IDs: {}", packageIds);
        List<ServiceRepDto> services = queryGateway.query(GetAllServicesOfPackagesQuery.builder()
                .packageIds(packageIds)
                .build(), ResponseTypes.multipleInstancesOf(ServiceRepDto.class))
                .join();
        if (services.isEmpty()) {
            throw new ResourceNotFoundException("No package's services found for IDs: " + packageIds);
        }
        return services;
    }

    @SagaEventHandler(associationProperty = "medicalFormId")
    public void handle(InvoiceCreatedEvent event) {
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.INVOICE_CREATED;
        // Send command add Create Examination: patientId, examinationId
        SagaLifecycle.associateWith("examinationId", this.examinationId);
        CreateExaminationCommand examCommand = CreateExaminationCommand.builder()
                .patientId(this.patientId)
                .examinationId(this.examinationId)
                .medicalFormId(this.medicalFormId)
                .createdByStaffId(this.createdByStaffId)
                .build();

        this.sendCmd(examCommand);

        this.stateMachine = ClinicWorkFlowProcessingStateMachine.PENDING_CREATE_EXAMINATION;
        debugTrace(examCommand);
    }

    @SagaEventHandler(associationProperty = "examinationId")
    public void handle(ExaminationCreatedEvent event) {

        log.warn("Received ExaminationCreatedEvent for examinationId: {}", event.examinationId());
        log.warn("Received ExaminationCreatedEvent for examinationId: {}", this.stateMachine);

        this.stateMachine = ClinicWorkFlowProcessingStateMachine.EXAMINATION_CREATED;
        debugTrace(event);
        // Send command add Medical Form to Queue
        processNextServiceOrPayment();

    }

    @SagaEventHandler(associationProperty = "queueItemId")
    private void handle(QueueItemCreatedEvent event) {
        if (this.stateMachine == ClinicWorkFlowProcessingStateMachine.QUEUE_ITEM_CREATED) {
            return;
        }
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.QUEUE_ITEM_CREATED;
        debugTrace(event);
        clearCreateQueueItemDeadline();
        this.queueItemRetryCount = 0; // each service gets a fresh attempt budget
        Long qSize = queryGateway.query(new GetQueueSizeQuery(event.queueId()), ResponseTypes.instanceOf(Long.class))
                .join();
        wSNotifier.broadcast(event.queueId(), qSize);
    }

    @SagaEventHandler(associationProperty = "queueItemId")
    private void handle(QueueItemCompletedEvent event) {
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.QUEUE_ITEM_PROCESSED;
        debugTrace(event);
        if (this.completedServices.contains(event.serviceId())) {
            log.warn("Duplicate event: {}", event.serviceId());
            return;
        }

        // Dịch vụ vửa xử lý xong là PAYMENT_REQUEST -> complete medical form and end
        // saga
        if (event.serviceId()
                .equals("PAYMENT_REQUEST")) {
            log.info("[ClinicWorkFlowProcessingSaga] All services completed for medical form: {}", this.medicalFormId);

            // Send command to complete examination
            CompleteExaminationCommand completeExaminationCommand = CompleteExaminationCommand.builder()
                    .examinationId(this.examinationId)
                    .build();

            this.sendCmd(completeExaminationCommand);
            log.info("[ClinicWorkFlowProcessingSaga] Sent CompleteExaminationCommand for examinationId: {}",
                    this.examinationId);
            return;
        }

        ServiceRepDto serviceRepDto = this.requestServiceSorted.poll();

        log.warn("Processed service: {}", serviceRepDto.serviceId());

        this.completedServices.add(serviceRepDto.serviceId());

        processNextServiceOrPayment();
    }

    private void processNextServiceOrPayment() {
        // Dịch vụ vừa xử lý xong không phải là PAYMENT_REQUEST-> tiếp tục
        if (this.requestServiceSorted.isEmpty()) // Nếu hàng đợi rỗng -> đầy vào hàng đợi thanh toán.
        {
            // TODO: đầy vào hàng đợi thanh toán.
            ServiceRepDto paymentService = ServiceRepDto.builder()
                    .serviceId("PAYMENT_REQUEST")
                    .name("PAYMENT_REQUEST")
                    .departmentId(QueueItemAggregate.RECEPTION_QUEUE_ID)
                    .processingPriority(9999)
                    .build();
            this.requestServiceSorted.add(paymentService);
        }

        ServiceRepDto serviceToProcess = this.requestServiceSorted.peek();
        log.warn("Next service: {}", serviceToProcess.serviceId());
        this.queueItemProcessingId = UUID.randomUUID()
                .toString();
        SagaLifecycle.associateWith("queueItemId", this.queueItemProcessingId);

        // Xác định type dựa trên serviceId
        QueueItemType queueItemType = determineQueueItemType(serviceToProcess.serviceId());

        CreateQueueItemCommand cmd = CreateQueueItemCommand.builder()
                .queueItemId(queueItemProcessingId)
                .medicalFormId(this.medicalFormId)
                .serviceId(serviceToProcess.serviceId())
                .queueId(serviceToProcess.departmentId())
                .type(queueItemType)
                .build();

        this.stateMachine = ClinicWorkFlowProcessingStateMachine.PENDING_CREATE_QUEUE_ITEM;
        this.sendCmd(cmd);
        setCreateQueueItemDeadline(cmd);
    }

    /**
     * Xác định loại hàng đợi dựa trên serviceId
     */
    private QueueItemType determineQueueItemType(String serviceId) {
        if ("PAYMENT_REQUEST".equals(serviceId)) {
            return QueueItemType.RECEPTION_PAYMENT;
        }
        // Mặc định là EXAM_SERVICE cho các dịch vụ khám/cận lâm sàng
        return QueueItemType.EXAM_SERVICE;
    }

    private void sendCmd(Object cmd) {
        commandGateway.send(cmd)
                .whenComplete((result, throwable) -> {
                    if (throwable != null) {
                        Throwable cause = throwable.getCause() != null ? throwable.getCause() : throwable;
                        log.error("[ClinicWorkFlowProcessingSaga] {} failed: {} ({})",
                                cmd.getClass().getSimpleName(), throwable.getMessage(), cause.toString());
                    }
                });
    }

    private void debugTrace(Object obj) {
        log.debug("[ExamWorkFlowProcessingSaga] State Machine: {}", this.stateMachine);
        log.debug("[ExamWorkFlowProcessingSaga] Object: {}", obj.toString());
    }

    /**
     * The queue item was not created within {@link #QUEUE_ITEM_RETRY_INTERVAL}.
     *
     * <p>Attempts are counted: after {@link #MAX_QUEUE_ITEM_RETRY} we give up and report failure
     * instead of resending the command forever.
     */
    @DeadlineHandler(deadlineName = QUEUE_ITEM_DEADLINE)
    public void onTimeout(CreateQueueItemCommand cmd) {
        if (this.queueItemRetryCount >= MAX_QUEUE_ITEM_RETRY) {
            log.error("[ClinicWorkFlowProcessingSaga] Gave up creating queue item {} (service {}) after {} attempts.",
                    cmd.queueItemId(), cmd.serviceId(), this.queueItemRetryCount);
            failWorkflow("CREATE_QUEUE_ITEM_FAILED",
                    "Không tạo được phiếu chờ cho dịch vụ " + cmd.serviceId());
            return;
        }

        this.queueItemRetryCount++;
        log.warn("[ClinicWorkFlowProcessingSaga] Deadline for QueueItem {} (service {}). Retry {}/{}.",
                cmd.queueItemId(), cmd.serviceId(), this.queueItemRetryCount, MAX_QUEUE_ITEM_RETRY);
        this.sendCmd(cmd);
        setCreateQueueItemDeadline(cmd);
    }

    /** Overall workflow timeout - never let a form hang silently. */
    @DeadlineHandler(deadlineName = WORKFLOW_DEADLINE)
    public void onWorkflowTimeout(String medicalFormId) {
        log.error("[ClinicWorkFlowProcessingSaga] Workflow for form {} timed out in state {}.",
                medicalFormId, this.stateMachine);
        failWorkflow("WORKFLOW_TIMEOUT", "Quy trình khám quá hạn ở bước " + this.stateMachine);
    }

    /**
     * Ends the workflow in a failed state, observably.
     *
     * <p>Emits {@link ClinicWorkFlowFailedEvent} so projections, WebSocket and alerting all see it.
     */
    private void failWorkflow(String stage, String reason) {
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.FAILED;
        clearCreateQueueItemDeadline();
        clearWorkflowDeadline();

        eventGateway.publish(ClinicWorkFlowFailedEvent.builder()
                .medicalFormId(this.medicalFormId)
                .patientId(this.patientId)
                .stage(stage)
                .reason(reason)
                .build());

        SagaLifecycle.end();
    }

    private void setCreateQueueItemDeadline(Object cmd) {
        deadlineManager.schedule(QUEUE_ITEM_RETRY_INTERVAL, QUEUE_ITEM_DEADLINE, cmd);
    }

    private void clearCreateQueueItemDeadline() {
        deadlineManager.cancelAllWithinScope(QUEUE_ITEM_DEADLINE);
    }

    private void clearWorkflowDeadline() {
        if (this.workflowDeadlineId != null) {
            deadlineManager.cancelSchedule(WORKFLOW_DEADLINE, this.workflowDeadlineId);
            this.workflowDeadlineId = null;
        }
    }

    @SagaEventHandler(associationProperty = "examinationId")
    public void handle(ExaminationCompletedEvent event) {
        log.info("[ClinicWorkFlowProcessingSaga] Examination completed: {}. Completing medical form.",
                event.examinationId());
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.EXAMINATION_COMPLETED;

        // Send command to complete medical form
        CompleteMedicalFormCommand completeMedicalFormCommand = CompleteMedicalFormCommand.builder()
                .medicalFormId(this.medicalFormId)
                .build();

        this.sendCmd(completeMedicalFormCommand);
    }

    @SagaEventHandler(associationProperty = "medicalFormId")
    public void handle(MedicalFormCompletedEvent event) {
        log.info("[ClinicWorkFlowProcessingSaga] Medical form completed: {}. Ending saga.", event.medicalFormId());
        this.stateMachine = ClinicWorkFlowProcessingStateMachine.MEDICAL_FORM_COMPLETED;
        clearWorkflowDeadline(); // do not leave an orphan deadline for an ended saga
        SagaLifecycle.end();
    }

}
