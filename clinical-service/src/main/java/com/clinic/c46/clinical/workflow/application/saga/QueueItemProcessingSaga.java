package com.clinic.c46.clinical.workflow.application.saga;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.clinical.contract.event.ResultAddedEvent;
import com.clinic.c46.booking.contract.event.TransactionCompletedEvent;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.contract.query.GetQueueSizeQuery;
import com.clinic.c46.clinical.workflow.application.dto.MedicalFormWithExamDetailsDto;
import com.clinic.c46.clinical.workflow.application.dto.MedicalFormWithInvoiceDetailsDto;
import com.clinic.c46.clinical.workflow.application.dto.QueueItemResponse;
import com.clinic.c46.clinical.workflow.application.query.GetQueueItemResponseByIdQuery;
import com.clinic.c46.clinical.workflow.application.port.out.WebSocketNotifier;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import com.clinic.c46.clinical.workflow.domain.command.CompleteQueueItemCommand;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemTakenEvent;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionException;

/**
 * Lifecycle of one queue item: EXAM_SERVICE waits for {@link ResultAddedEvent},
 * RECEPTION_PAYMENT waits for {@link TransactionCompletedEvent}.
 *
 * <p>Error policy - do NOT wrap the handlers in a catch-all that ends the saga:
 * <ul>
 *   <li><b>Transient</b> (read model lag, query bus down) -> let it propagate. The processor
 *       retries and the DLQ catches it. Ending the saga here would strand the queue item in
 *       {@code IN_PROGRESS}, stall the parent workflow and block the doctor.</li>
 *   <li><b>Business</b> (unknown item type) -> may end the saga.</li>
 *   <li><b>Side concerns</b> (WebSocket notify) -> log only, never break the saga.</li>
 * </ul>
 *
 * <p>Read model lag is expected: {@code QueueItemProjector} runs on the {@code "default"} group
 * while this saga runs on its own processor, with no ordering guarantee between them.
 */
@Saga
@NoArgsConstructor
@Slf4j
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@ProcessingGroup("QueueItemProcessingSagaProcessor")
public class QueueItemProcessingSaga {

    @Autowired
    @JsonIgnore
    private transient QueryGateway queryGateway;

    @Autowired
    @JsonIgnore
    private transient CommandGateway commandGateway;

    @Autowired
    @JsonIgnore
    private transient WebSocketNotifier wSNotifier;

    // Saga state variables
    private String staffId;
    private String queueId;
    private String queueItemId;
    private QueueItemType queueItemType;
    private String invoiceId;
    /** Service this item waits for - prevents completing the wrong item when a result arrives. */
    private String serviceId;

    private QueueItemProcessingStateMachine stateMachine;

    /**
     * Starts when a doctor or receptionist takes the item.
     *
     * <p>No catch-all here: transient errors must propagate so the processor can retry.
     */
    @StartSaga
    @SagaEventHandler(associationProperty = "queueItemId")
    public void on(QueueItemTakenEvent event) {
        log.info("[QueueItemProcessingSaga] START: QueueItemId: {}, StaffId: {}, Type: {}",
                event.queueItemId(), event.staffId(), event.type());

        this.queueId = event.queueId();
        this.staffId = event.staffId();
        this.queueItemId = event.queueItemId();
        this.queueItemType = event.type();

        SagaLifecycle.associateWith("staffId", event.staffId());

        this.stateMachine = QueueItemProcessingStateMachine.PENDING_SEND_ITEM;

        if (event.type() == null) {
            // BUSINESS error: an item with no type will never succeed on retry.
            log.error("[QueueItemProcessingSaga] Unknown queue item type for item {} - ending saga",
                    event.queueItemId());
            notifyErrorSafely("Phiếu chờ không xác định được loại xử lý.");
            SagaLifecycle.end();
            return;
        }

        // Everything below is TRANSIENT and propagates for the processor to retry.
        QueueItemResponse queueItem = loadQueueItem(event.queueItemId());
        this.serviceId = queueItem.requestedService()
                .map(s -> s.serviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Dịch vụ yêu cầu"));

        switch (event.type()) {
            case EXAM_SERVICE -> associateWithExamination(queueItem);
            case RECEPTION_PAYMENT -> associateWithInvoice(queueItem);
        }

        // Notification is a side concern: a failure here must not break the saga.
        notifyStaffSafely(queueItem);
    }

    /**
     * Reads the item from the read model. Missing rows throw on purpose: usually the projector
     * just ran after the saga, and the next retry will see the data.
     */
    private QueueItemResponse loadQueueItem(String queueItemId) {
        Optional<QueueItemResponse> response = queryGateway.query(
                        new GetQueueItemResponseByIdQuery(queueItemId),
                        ResponseTypes.optionalInstanceOf(QueueItemResponse.class))
                .join();

        QueueItemResponse queueItem = response.orElseThrow(() -> {
            log.warn("[QueueItemProcessingSaga] Read model has no item {} yet - will retry", queueItemId);
            return new ResourceNotFoundException("Phiếu chờ của bệnh nhân");
        });

        if (queueItem.medicalForm().isEmpty()) {
            throw new ResourceNotFoundException("Phiếu khám của bệnh nhân");
        }
        return queueItem;
    }

    private void associateWithExamination(QueueItemResponse queueItem) {
        if (queueItem.medicalForm().get() instanceof MedicalFormWithExamDetailsDto examForm) {
            String examId = examForm.examination()
                    .map(e -> e.id())
                    .orElseThrow(() -> new ResourceNotFoundException("Thông tin lượt khám trong phiếu khám"));
            SagaLifecycle.associateWith("examinationId", examId);
            log.info("[QueueItemProcessingSaga] Associated with examinationId: {}", examId);
        } else {
            throw new ResourceNotFoundException("Thông tin lượt khám trong phiếu khám");
        }
        this.stateMachine = QueueItemProcessingStateMachine.PENDING_CREATE_RESULT;
    }

    private void associateWithInvoice(QueueItemResponse queueItem) {
        if (queueItem.medicalForm().get() instanceof MedicalFormWithInvoiceDetailsDto invoiceForm) {
            this.invoiceId = invoiceForm.invoice()
                    .map(i -> i.invoiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Thông tin hóa đơn trong phiếu khám"));
            SagaLifecycle.associateWith("invoiceId", this.invoiceId);
            log.info("[QueueItemProcessingSaga] Associated with invoiceId: {}", this.invoiceId);
        } else {
            throw new ResourceNotFoundException("Thông tin hóa đơn trong phiếu khám");
        }
        this.stateMachine = QueueItemProcessingStateMachine.WAITING_FOR_PAYMENT;
    }

    /**
     * A result was added.
     *
     * <p>Only completes when the result belongs to THIS item service: one examination has many
     * services and the saga is associated by {@code examinationId}, so a result for another
     * service would otherwise complete the wrong item.
     */
    @SagaEventHandler(associationProperty = "examinationId")
    public void handle(ResultAddedEvent event) {
        if (this.queueItemType != QueueItemType.EXAM_SERVICE) {
            log.warn("[QueueItemProcessingSaga] Ignoring ResultAddedEvent for item of type {}", this.queueItemType);
            return;
        }
        if (!Objects.equals(this.serviceId, event.serviceId())) {
            log.info("[QueueItemProcessingSaga] Ignoring result for service {} - item {} waits for service {}",
                    event.serviceId(), this.queueItemId, this.serviceId);
            return;
        }

        log.info("[QueueItemProcessingSaga] ResultAddedEvent matched. QueueItemId: {}, DoctorId: {}",
                this.queueItemId, event.doctorId());
        this.stateMachine = QueueItemProcessingStateMachine.RESULT_CREATED;

        completeQueueItem();
    }

    @SagaEventHandler(associationProperty = "invoiceId")
    public void handle(TransactionCompletedEvent event) {
        if (this.queueItemType != QueueItemType.RECEPTION_PAYMENT) {
            log.warn("[QueueItemProcessingSaga] Ignoring TransactionCompletedEvent for item of type {}",
                    this.queueItemType);
            return;
        }

        log.info("[QueueItemProcessingSaga] TransactionCompletedEvent. InvoiceId: {}, TransactionId: {}",
                event.invoiceId(), event.transactionId());
        this.stateMachine = QueueItemProcessingStateMachine.PAYMENT_COMPLETED;

        completeQueueItem();
    }

    private void completeQueueItem() {
        commandGateway.send(new CompleteQueueItemCommand(queueItemId, staffId))
                .whenComplete((result, throwable) -> {
                    if (throwable == null) {
                        log.info("[QueueItemProcessingSaga] Queue item completed. QueueItemId: {}", queueItemId);
                        return;
                    }
                    Throwable actual = unwrap(throwable);
                    if (actual instanceof IllegalStateException) {
                        // Item not taken yet / already completed - not a system error.
                        log.warn("[QueueItemProcessingSaga] IllegalStateException: {}", actual.getMessage());
                        return;
                    }
                    log.error("[QueueItemProcessingSaga] Error completing queue item {}: {}",
                            queueItemId, actual.getMessage());
                });
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable actual = throwable;
        if (actual instanceof CompletionException && actual.getCause() != null) {
            actual = actual.getCause();
        }
        if (actual instanceof CommandExecutionException && actual.getCause() != null) {
            actual = actual.getCause();
        }
        return actual;
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "queueItemId")
    public void handle(QueueItemCompletedEvent event) {
        log.info("[QueueItemProcessingSaga] QueueItemCompletedEvent. QueueItemId: {}", event.queueItemId());
        this.stateMachine = QueueItemProcessingStateMachine.COMPLETED;
    }

    /** Notifies the doctor - a side concern, never breaks the saga. */
    private void notifyStaffSafely(QueueItemResponse queueItem) {
        try {
            wSNotifier.sendToUser(this.staffId, queueItem);
            wSNotifier.broadcast(this.queueId, queueSize(this.queueId));
        } catch (Exception e) {
            log.warn("[QueueItemProcessingSaga] Could not send WebSocket notification to {}: {}",
                    this.staffId, e.getMessage());
        }
    }

    private void notifyErrorSafely(String message) {
        if (this.staffId == null) {
            return;
        }
        try {
            wSNotifier.notifyErrorToUser(this.staffId, message);
        } catch (Exception e) {
            log.warn("[QueueItemProcessingSaga] Could not send error notification: {}", e.getMessage());
        }
    }

    private Long queueSize(String queueId) {
        try {
            return queryGateway.query(new GetQueueSizeQuery(queueId), ResponseTypes.instanceOf(Long.class))
                    .join();
        } catch (Exception e) {
            log.warn("[QueueItemProcessingSaga] Could not read queue size: {}", e.getMessage());
            return 0L;
        }
    }
}
