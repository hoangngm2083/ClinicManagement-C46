package com.clinic.c46.ExaminationFlowService.application.saga;

import com.clinic.c46.CommonService.dto.ExamDetailsDto;
import com.clinic.c46.CommonService.dto.InvoiceDetailsDto;
import com.clinic.c46.CommonService.event.examination.ResultAddedEvent;
import com.clinic.c46.CommonService.event.payment.TransactionCompletedEvent;
import com.clinic.c46.CommonService.exception.ResourceNotFoundException;
import com.clinic.c46.ExaminationFlowService.application.dto.MedicalFormWithExamDetailsDto;
import com.clinic.c46.ExaminationFlowService.application.dto.MedicalFormWithInvoiceDetailsDto;
import com.clinic.c46.ExaminationFlowService.application.dto.QueueItemResponse;
import com.clinic.c46.ExaminationFlowService.application.dto.ServiceRepDto;
import com.clinic.c46.ExaminationFlowService.application.service.websocket.WebSocketNotifier;
import com.clinic.c46.ExaminationFlowService.domain.aggregate.QueueItemType;
import com.clinic.c46.ExaminationFlowService.domain.command.CompleteQueueItemCommand;
import com.clinic.c46.ExaminationFlowService.domain.event.QueueItemCompletedEvent;
import com.clinic.c46.ExaminationFlowService.domain.event.QueueItemTakenEvent;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.test.saga.SagaTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Error policy of the queue item saga.
 *
 * <p>A catch-all that ends the saga turns ordinary read-model lag into a permanent stall: the item
 * stays IN_PROGRESS, the parent workflow never completes and the doctor stays blocked. Transient
 * errors must propagate; only business errors may end the saga.
 */
class QueueItemProcessingSagaTest {

    private static final String QUEUE_ITEM_ID = "qi-1";
    private static final String STAFF_ID = "staff-1";
    private static final String QUEUE_ID = "dept-1";
    private static final String EXAM_ID = "exam-1";
    private static final String INVOICE_ID = "inv-1";
    private static final String SERVICE_ID = "svc-1";

    private SagaTestFixture<QueueItemProcessingSaga> fixture;
    private QueryGateway queryGateway;
    private WebSocketNotifier notifier;

    @BeforeEach
    void setUp() {
        fixture = new SagaTestFixture<>(QueueItemProcessingSaga.class);
        // Same as production (EventProcessorErrorHandlingConfig): errors must propagate
        // so the TrackingEventProcessor retries and eventually uses the dead-letter queue.
        fixture.registerListenerInvocationErrorHandler(PropagatingErrorHandler.instance());
        queryGateway = Mockito.mock(QueryGateway.class);
        notifier = Mockito.mock(WebSocketNotifier.class);
        fixture.registerResource(queryGateway);
        fixture.registerResource(notifier);
        fixture.registerResource(fixture.getCommandBus());

        // GetQueueSizeQuery
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(Optional.empty()));
    }

    private static QueueItemTakenEvent taken(QueueItemType type) {
        return QueueItemTakenEvent.builder()
                .queueItemId(QUEUE_ITEM_ID).staffId(STAFF_ID).queueId(QUEUE_ID).type(type).build();
    }

    private static ServiceRepDto service() {
        return ServiceRepDto.builder()
                .serviceId(SERVICE_ID).name("Xet nghiem mau").processingPriority(1)
                .departmentId(QUEUE_ID).build();
    }

    private static QueueItemResponse examQueueItem() {
        return QueueItemResponse.builder()
                .queueItemId(QUEUE_ITEM_ID)
                .type(QueueItemType.EXAM_SERVICE)
                .requestedService(Optional.of(service()))
                .medicalForm(Optional.of(MedicalFormWithExamDetailsDto.builder()
                        .id("form-1")
                        .medicalFormStatus("CREATED")
                        .examination(Optional.of(ExamDetailsDto.builder()
                                .id(EXAM_ID).patientId("pat-1").patientName("Nguyen Van A")
                                .patientEmail("a@example.com").medicalFormId("form-1")
                                .results(List.of()).build()))
                        .build()))
                .build();
    }

    private static QueueItemResponse paymentQueueItem() {
        return QueueItemResponse.builder()
                .queueItemId(QUEUE_ITEM_ID)
                .type(QueueItemType.RECEPTION_PAYMENT)
                .requestedService(Optional.of(service()))
                .medicalForm(Optional.of(MedicalFormWithInvoiceDetailsDto.builder()
                        .id("form-1")
                        .medicalFormStatus("CREATED")
                        .invoice(Optional.of(InvoiceDetailsDto.builder()
                                .invoiceId(INVOICE_ID).patientId("pat-1").patientName("Nguyen Van A")
                                .patientEmail("a@example.com").patientPhone("0900000000")
                                .medicalPackages(Set.of()).totalAmount(BigDecimal.TEN)
                                .status("PENDING_PAYMENT").build()))
                        .build()))
                .build();
    }

    @SuppressWarnings("unchecked")
    private void givenQueueItem(QueueItemResponse item) {
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenAnswer(inv -> {
                    Object q = inv.getArgument(0);
                    if (q.getClass().getSimpleName().startsWith("GetQueueItemResponse")) {
                        return CompletableFuture.completedFuture(Optional.of(item));
                    }
                    return CompletableFuture.completedFuture(0L);
                });
    }

    @SuppressWarnings("unchecked")
    private void givenReadModelNotReadyYet() {
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenAnswer(inv -> {
                    Object q = inv.getArgument(0);
                    if (q.getClass().getSimpleName().startsWith("GetQueueItemResponse")) {
                        return CompletableFuture.completedFuture(Optional.empty()); // projector chua kip
                    }
                    return CompletableFuture.completedFuture(0L);
                });
    }

    // --- C4: transient errors must NOT kill the saga -------------------------

    @Test
    @DisplayName("C4: read model lag MUST propagate for the processor to retry, saga must NOT end")
    void transientReadModelLagMustNotKillTheSaga() {
        givenReadModelNotReadyYet();

        assertThatThrownBy(() -> fixture.givenNoPriorActivity()
                .whenPublishingA(taken(QueueItemType.EXAM_SERVICE)))
                .as("swallowing and ending strands the item and the whole patient workflow")
                .hasRootCauseInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("C4: query bus failures must propagate too, never end the saga")
    void transientInfrastructureFailureMustNotKillTheSaga() {
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenThrow(new IllegalStateException("query bus down"));

        assertThatThrownBy(() -> fixture.givenNoPriorActivity()
                .whenPublishingA(taken(QueueItemType.EXAM_SERVICE)))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("C4: once the read model catches up the saga proceeds normally")
    void recoversOnceTheReadModelCatchesUp() {
        givenQueueItem(examQueueItem());

        fixture.givenNoPriorActivity()
                .whenPublishingA(taken(QueueItemType.EXAM_SERVICE))
                .expectActiveSagas(1);
    }

    @Test
    @DisplayName("C4: an invalid item type is a BUSINESS error -> may end the saga")
    void unknownQueueItemTypeEndsTheSaga() {
        givenQueueItem(examQueueItem());

        fixture.givenNoPriorActivity()
                .whenPublishingA(QueueItemTakenEvent.builder()
                        .queueItemId(QUEUE_ITEM_ID).staffId(STAFF_ID).queueId(QUEUE_ID).type(null).build())
                .expectActiveSagas(0);
    }

    // --- luong kham ----------------------------------------------------------

    @Test
    @DisplayName("EXAM_SERVICE: a result for the right service sends CompleteQueueItemCommand")
    void completesExamItemWhenResultIsAdded() {
        givenQueueItem(examQueueItem());

        fixture.givenAPublished(taken(QueueItemType.EXAM_SERVICE))
                .whenPublishingA(ResultAddedEvent.builder()
                        .examinationId(EXAM_ID).doctorId(STAFF_ID).serviceId(SERVICE_ID).build())
                .expectDispatchedCommands(new CompleteQueueItemCommand(QUEUE_ITEM_ID, STAFF_ID));
    }

    @Test
    @DisplayName("EXAM_SERVICE: a result for ANOTHER service must not complete the waiting item")
    void ignoresResultForAnotherService() {
        givenQueueItem(examQueueItem());

        fixture.givenAPublished(taken(QueueItemType.EXAM_SERVICE))
                .whenPublishingA(ResultAddedEvent.builder()
                        .examinationId(EXAM_ID).doctorId(STAFF_ID).serviceId("svc-khac").build())
                .expectNoDispatchedCommands();
    }

    @Test
    @DisplayName("RECEPTION_PAYMENT: payment done -> send CompleteQueueItemCommand")
    void completesPaymentItemWhenTransactionCompletes() {
        givenQueueItem(paymentQueueItem());

        fixture.givenAPublished(taken(QueueItemType.RECEPTION_PAYMENT))
                .whenPublishingA(TransactionCompletedEvent.builder()
                        .transactionId("tx-1").invoiceId(INVOICE_ID)
                        .transactionStatus("SUCCEEDED").gatewayTransactionId("g-1").build())
                .expectDispatchedCommands(new CompleteQueueItemCommand(QUEUE_ITEM_ID, STAFF_ID));
    }

    @Test
    @DisplayName("QueueItemCompletedEvent ends the saga")
    void endsOnCompletion() {
        givenQueueItem(examQueueItem());

        fixture.givenAPublished(taken(QueueItemType.EXAM_SERVICE))
                .whenPublishingA(new QueueItemCompletedEvent(QUEUE_ITEM_ID, STAFF_ID, SERVICE_ID))
                .expectActiveSagas(0);
    }

    @Test
    @DisplayName("The doctor is notified over WebSocket when taking an item")
    void notifiesStaffOnTake() {
        givenQueueItem(examQueueItem());

        fixture.givenNoPriorActivity()
                .whenPublishingA(taken(QueueItemType.EXAM_SERVICE));

        Mockito.verify(notifier).sendToUser(Mockito.eq(STAFF_ID), any());
    }

    @Test
    @DisplayName("A WebSocket failure must not break the saga (notification is a side concern)")
    void webSocketFailureDoesNotBreakTheSaga() {
        givenQueueItem(examQueueItem());
        Mockito.doThrow(new IllegalStateException("ws down"))
                .when(notifier).sendToUser(Mockito.anyString(), any());

        fixture.givenNoPriorActivity()
                .whenPublishingA(taken(QueueItemType.EXAM_SERVICE))
                .expectActiveSagas(1);
    }

    @Test
    @DisplayName("Sanity: the test DTOs use the right type per item kind")
    void fixturesAreWellFormed() {
        assertThat(examQueueItem().medicalForm()).containsInstanceOf(MedicalFormWithExamDetailsDto.class);
        assertThat(paymentQueueItem().medicalForm()).containsInstanceOf(MedicalFormWithInvoiceDetailsDto.class);
    }
}
