package com.clinic.c46.clinical.workflow.application.saga;

import com.clinic.c46.clinical.examination.domain.command.CreateExaminationCommand;
import com.clinic.c46.clinical.contract.event.ExaminationCreatedEvent;
import com.clinic.c46.clinical.contract.event.MedicalFormBillingRequestedEvent;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.clinical.workflow.application.dto.ServiceRepDto;
import com.clinic.c46.clinical.workflow.application.port.out.WebSocketNotifier;
import com.clinic.c46.clinical.workflow.domain.command.CreateQueueItemCommand;
import com.clinic.c46.clinical.workflow.domain.event.ClinicWorkFlowFailedEvent;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCreatedEvent;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.test.matchers.Matchers;
import org.axonframework.test.saga.SagaTestFixture;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Failure handling of the clinic workflow saga.
 *
 * <p>A happy-path-only saga hangs silently: a failed command only logged, and the queue-item
 * deadline retried forever. Retries must be capped, the workflow must have an overall deadline,
 * and giving up must emit {@link ClinicWorkFlowFailedEvent}.
 */
class ClinicWorkFlowProcessingSagaTest {

    private static final String MEDICAL_FORM_ID = "form-1";
    private static final String PATIENT_ID = "pat-1";
    private static final String INVOICE_ID = "inv-1";
    private static final String EXAM_ID = "exam-1";
    private static final String SERVICE_ID = "svc-1";
    private static final String DEPARTMENT_ID = "dept-1";
    private static final String RECEPTIONIST_ID = "staff-le-tan-1";

    private SagaTestFixture<ClinicWorkFlowProcessingSaga> fixture;
    private QueryGateway queryGateway;

    @BeforeEach
    void setUp() {
        fixture = new SagaTestFixture<>(ClinicWorkFlowProcessingSaga.class);
        fixture.registerListenerInvocationErrorHandler(PropagatingErrorHandler.instance());

        queryGateway = Mockito.mock(QueryGateway.class);
        fixture.registerResource(queryGateway);
        fixture.registerResource(Mockito.mock(WebSocketNotifier.class));
        fixture.registerResource(org.axonframework.eventhandling.gateway.DefaultEventGateway.builder()
                .eventBus(fixture.getEventBus())
                .build());

        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenAnswer(inv -> {
                    Object q = inv.getArgument(0);
                    String name = q.getClass().getSimpleName();
                    if (name.startsWith("GetAllServicesOfPackages")) {
                        return CompletableFuture.completedFuture(List.of(service()));
                    }
                    if (name.startsWith("GetAppointmentByPatientIdAndDate")) {
                        return CompletableFuture.completedFuture(Optional.empty());
                    }
                    return CompletableFuture.completedFuture(0L);
                });
    }

    private static ServiceRepDto service() {
        return ServiceRepDto.builder()
                .serviceId(SERVICE_ID).name("Xet nghiem mau")
                .processingPriority(1).departmentId(DEPARTMENT_ID).build();
    }

    private static MedicalFormCreatedEvent formCreated() {
        return MedicalFormCreatedEvent.builder()
                .medicalFormId(MEDICAL_FORM_ID).patientId(PATIENT_ID)
                .invoiceId(INVOICE_ID).examinationId(EXAM_ID)
                .packageIds(Set.of("pkg-1")).status("CREATED")
                .createdByStaffId(RECEPTIONIST_ID).build();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Matcher publishedFailure() {
        return Matchers.listWithAnyOf(
                Matchers.messageWithPayload(org.hamcrest.Matchers.instanceOf(ClinicWorkFlowFailedEvent.class)));
    }

    // --- happy path (chong regression) ---------------------------------------

    /**
     * The request must carry the form's own {@code invoiceId}: {@code MedicalFormView.invoiceId} is what the
     * payment queue item later looks the invoice up by, so billing may not mint an id of its own.
     */
    @Test
    @DisplayName("Medical form created -> publish MedicalFormBillingRequestedEvent for the form's own invoiceId")
    void startsByCreatingTheInvoice() {
        fixture.givenNoPriorActivity()
                .whenPublishingA(formCreated())
                .expectActiveSagas(1)
                .expectPublishedEvents(MedicalFormBillingRequestedEvent.builder()
                        .medicalFormId(MEDICAL_FORM_ID).invoiceId(INVOICE_ID).snapshotPrice(null)
                        .patientId(PATIENT_ID).packageIds(Set.of("pkg-1")).build());
    }

    @Test
    @DisplayName("Invoice created -> send CreateExaminationCommand carrying the form and the receptionist")
    void createsExaminationAfterInvoice() {
        fixture.givenAPublished(formCreated())
                .whenPublishingA(InvoiceCreatedEvent.builder()
                        .invoiceId(INVOICE_ID).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(null).build())
                .expectDispatchedCommands(CreateExaminationCommand.builder()
                        .examinationId(EXAM_ID).patientId(PATIENT_ID).medicalFormId(MEDICAL_FORM_ID)
                        .createdByStaffId(RECEPTIONIST_ID).build());
    }

    @Test
    @DisplayName("Examination created -> push the first service into the queue")
    void enqueuesFirstServiceAfterExamination() {
        fixture.givenAPublished(formCreated())
                .andThenAPublished(InvoiceCreatedEvent.builder()
                        .invoiceId(INVOICE_ID).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(null).build())
                .whenPublishingA(ExaminationCreatedEvent.builder()
                        .examinationId(EXAM_ID).patientId(PATIENT_ID).medicalFormId(MEDICAL_FORM_ID).build())
                .expectDispatchedCommandsMatching(Matchers.payloadsMatching(Matchers.listWithAnyOf(
                        org.hamcrest.Matchers.instanceOf(CreateQueueItemCommand.class))));
    }

    // --- H6: retry co gioi han ------------------------------------------------

    @Test
    @DisplayName("H6: queue item not created yet -> retried after 5 minutes (attempts remain)")
    void retriesQueueItemCreation() {
        givenWaitingForQueueItem()
                .whenTimeElapses(Duration.ofMinutes(6))
                .expectActiveSagas(1)
                .expectDispatchedCommandsMatching(Matchers.payloadsMatching(Matchers.listWithAnyOf(
                        org.hamcrest.Matchers.instanceOf(CreateQueueItemCommand.class))));
    }

    @Test
    @DisplayName("H6: past MAX_QUEUE_ITEM_RETRY it GIVES UP, emits ClinicWorkFlowFailedEvent and ends")
    void givesUpAfterMaxRetries() {
        // Moi 5 phut la mot luot retry; vuot qua so luot cho phep.
        givenWaitingForQueueItem()
                .whenTimeElapses(Duration.ofMinutes(5L * (ClinicWorkFlowProcessingSaga.MAX_QUEUE_ITEM_RETRY + 2)))
                .expectPublishedEventsMatching(publishedFailure())
                .expectActiveSagas(0);
    }

    // --- H6: deadline tong cho cac buoc dau ------------------------------------

    @Test
    @DisplayName("H6: a silently stuck invoice step must be ended by the overall deadline")
    void overallDeadlineEndsAStuckWorkflow() {
        fixture.givenNoPriorActivity()
                .whenPublishingA(formCreated())
                .expectScheduledDeadlineWithName(
                        ClinicWorkFlowProcessingSaga.WORKFLOW_TIMEOUT, "clinic-workflow-timeout");
    }

    @Test
    @DisplayName("H6: stuck past the overall deadline -> failure becomes observable")
    void stuckAtInvoiceCreationFailsTheWorkflow() {
        fixture.givenAPublished(formCreated())
                .whenTimeElapses(ClinicWorkFlowProcessingSaga.WORKFLOW_TIMEOUT.plusMinutes(1))
                .expectPublishedEventsMatching(publishedFailure())
                .expectActiveSagas(0);
    }

    @Test
    @DisplayName("H6: a package with no services ends the saga and reports failure")
    void endsWhenPackagesHaveNoServices() {
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenAnswer(inv -> {
                    String name = inv.getArgument(0).getClass().getSimpleName();
                    if (name.startsWith("GetAllServicesOfPackages")) {
                        return CompletableFuture.completedFuture(List.of());
                    }
                    return CompletableFuture.completedFuture(Optional.empty());
                });

        fixture.givenNoPriorActivity()
                .whenPublishingA(formCreated())
                .expectPublishedEventsMatching(publishedFailure())
                .expectActiveSagas(0);
    }

    /** Saga da di qua invoice + examination va dang cho QueueItemCreatedEvent. */
    private org.axonframework.test.saga.ContinuedGivenState givenWaitingForQueueItem() {
        return fixture.givenAPublished(formCreated())
                .andThenAPublished(InvoiceCreatedEvent.builder()
                        .invoiceId(INVOICE_ID).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(null).build())
                .andThenAPublished(ExaminationCreatedEvent.builder()
                        .examinationId(EXAM_ID).patientId(PATIENT_ID).medicalFormId(MEDICAL_FORM_ID).build());
    }
}
