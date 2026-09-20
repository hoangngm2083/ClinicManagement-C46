package com.clinic.c46.PaymentService.domain.aggregate;

import com.clinic.c46.CommonService.command.payment.CreateInvoiceCommand;
import com.clinic.c46.CommonService.event.payment.InvoiceCreatedEvent;
import com.clinic.c46.PaymentService.domain.command.InitiatePaymentCommand;
import com.clinic.c46.PaymentService.domain.command.MarkInvoicePaidCommand;
import com.clinic.c46.PaymentService.domain.command.ReleasePaymentCommand;
import com.clinic.c46.PaymentService.domain.event.InvoicePaidEvent;
import com.clinic.c46.PaymentService.domain.event.PaymentInitiatedEvent;
import com.clinic.c46.PaymentService.domain.event.PaymentReleasedEvent;
import com.clinic.c46.PaymentService.domain.exception.InvoiceAlreadyPaidException;
import com.clinic.c46.PaymentService.domain.exception.PaymentAlreadyInProgressException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

/**
 * The invoice is the consistency boundary for payment.
 *
 * <p>Two concurrent requests must not both open a transaction - that hands out two VNPay payment
 * URLs for one invoice and the patient can be charged twice.
 */
class InvoiceAggregateTest {

    private static final String INVOICE_ID = "inv-1";
    private static final String MEDICAL_FORM_ID = "form-1";
    private static final BigDecimal AMOUNT = BigDecimal.valueOf(500_000);

    private FixtureConfiguration<InvoiceAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(InvoiceAggregate.class);
    }

    private static InvoiceCreatedEvent created() {
        return InvoiceCreatedEvent.builder()
                .invoiceId(INVOICE_ID).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(AMOUNT).build();
    }

    private static PaymentInitiatedEvent initiated(String transactionId) {
        return PaymentInitiatedEvent.builder()
                .invoiceId(INVOICE_ID).transactionId(transactionId)
                .paymentMethod("VNPAY").amount(AMOUNT).build();
    }

    private static InitiatePaymentCommand initiate(String transactionId) {
        return InitiatePaymentCommand.builder()
                .invoiceId(INVOICE_ID).transactionId(transactionId)
                .paymentMethod("VNPAY").amount(AMOUNT).build();
    }

    @Test
    @DisplayName("Create invoice -> InvoiceCreatedEvent, status PENDING_PAYMENT")
    void createsInvoice() {
        fixture.givenNoPriorActivity()
                .when(CreateInvoiceCommand.builder()
                        .invoiceId(INVOICE_ID).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(AMOUNT).build())
                .expectEvents(created());
    }

    // --- C3: khoa thanh toan dong thoi ---------------------------------------

    @Test
    @DisplayName("C3: the first payment is accepted")
    void firstPaymentIsAccepted() {
        fixture.given(created())
                .when(initiate("tx-1"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(initiated("tx-1"));
    }

    @Test
    @DisplayName("C3: another transaction running -> second command REJECTED (blocks double charge)")
    void rejectsASecondConcurrentPayment() {
        fixture.given(created(), initiated("tx-1"))
                .when(initiate("tx-2"))
                .expectException(PaymentAlreadyInProgressException.class)
                .expectNoEvents();
    }

    @Test
    @DisplayName("C3: resending the SAME transaction is idempotent, emits no new event")
    void resendingTheSameTransactionIsIdempotent() {
        fixture.given(created(), initiated("tx-1"))
                .when(initiate("tx-1"))
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }

    @Test
    @DisplayName("C3: an already paid invoice cannot open a new transaction")
    void rejectsPaymentOnAPaidInvoice() {
        fixture.given(created(), initiated("tx-1"),
                        InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build())
                .when(initiate("tx-2"))
                .expectException(InvoiceAlreadyPaidException.class)
                .expectNoEvents();
    }

    // --- a failed transaction must allow another attempt ----------------------

    @Test
    @DisplayName("A failed transaction is released -> invoice returns to PENDING_PAYMENT")
    void releasingAFailedPaymentUnlocksTheInvoice() {
        fixture.given(created(), initiated("tx-1"))
                .when(ReleasePaymentCommand.builder()
                        .invoiceId(INVOICE_ID).transactionId("tx-1").reason("FAILED").build())
                .expectEvents(PaymentReleasedEvent.builder()
                        .invoiceId(INVOICE_ID).transactionId("tx-1").reason("FAILED").build());
    }

    @Test
    @DisplayName("After release the patient can pay again")
    void canRetryAfterRelease() {
        fixture.given(created(), initiated("tx-1"),
                        PaymentReleasedEvent.builder()
                                .invoiceId(INVOICE_ID).transactionId("tx-1").reason("FAILED").build())
                .when(initiate("tx-2"))
                .expectEvents(initiated("tx-2"));
    }

    @Test
    @DisplayName("Releasing the wrong transaction is ignored and leaves the held lock alone")
    void ignoresReleaseForADifferentTransaction() {
        fixture.given(created(), initiated("tx-1"))
                .when(ReleasePaymentCommand.builder()
                        .invoiceId(INVOICE_ID).transactionId("tx-999").reason("FAILED").build())
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }

    @Test
    @DisplayName("Khong the giai phong hoa don da thanh toan")
    void cannotReleaseAPaidInvoice() {
        fixture.given(created(), initiated("tx-1"),
                        InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build())
                .when(ReleasePaymentCommand.builder()
                        .invoiceId(INVOICE_ID).transactionId("tx-1").reason("FAILED").build())
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }

    // --- danh dau da thanh toan ----------------------------------------------

    @Test
    @DisplayName("Successful transaction -> InvoicePaidEvent")
    void marksInvoiceAsPaid() {
        fixture.given(created(), initiated("tx-1"))
                .when(MarkInvoicePaidCommand.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build())
                .expectEvents(InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build());
    }

    @Test
    @DisplayName("A repeated IPN for the SAME transaction is idempotent, emits no duplicate event")
    void duplicateConfirmationForTheSameTransactionIsIdempotent() {
        fixture.given(created(), initiated("tx-1"),
                        InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build())
                .when(MarkInvoicePaidCommand.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build())
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }

    @Test
    @DisplayName("A DIFFERENT transaction claiming payment is rejected, never overwrites the payer")
    void rejectsPaymentConfirmationFromAnotherTransaction() {
        fixture.given(created(), initiated("tx-1"),
                        InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build())
                .when(MarkInvoicePaidCommand.builder().invoiceId(INVOICE_ID).transactionId("tx-2").build())
                .expectException(InvoiceAlreadyPaidException.class)
                .expectNoEvents();
    }

    @Test
    @DisplayName("Marking paid without an explicit initiate is still accepted (keeps cash flow working)")
    void allowsMarkingPaidEvenWithoutAnExplicitInitiate() {
        fixture.given(created())
                .when(MarkInvoicePaidCommand.builder().invoiceId(INVOICE_ID).transactionId("tx-cash").build())
                .expectEvents(InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-cash").build());
    }
}
