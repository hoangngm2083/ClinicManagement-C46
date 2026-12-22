package com.clinic.c46.booking.billing.domain.aggregate;

import org.axonframework.modelling.command.AggregateRoot;
import com.clinic.c46.booking.billing.domain.command.IssueInvoiceCommand;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.booking.billing.domain.command.InitiatePaymentCommand;
import com.clinic.c46.booking.billing.domain.command.MarkInvoicePaidCommand;
import com.clinic.c46.booking.billing.domain.command.ReleasePaymentCommand;
import com.clinic.c46.booking.contract.event.InvoicePaidEvent;
import com.clinic.c46.booking.billing.domain.event.PaymentInitiatedEvent;
import com.clinic.c46.booking.billing.domain.event.PaymentReleasedEvent;
import com.clinic.c46.booking.billing.domain.exception.InvoiceAlreadyPaidException;
import com.clinic.c46.booking.billing.domain.exception.PaymentAlreadyInProgressException;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateCreationPolicy;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.CreationPolicy;
import org.axonframework.spring.stereotype.Aggregate;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Invoice - the consistency boundary for payment.
 *
 * <p>The decision to open a payment MUST live here, not in the service reading the read model:
 * a check-then-act on eventually consistent data lets two concurrent requests both create a
 * transaction and hand out two VNPay payment URLs for one invoice (double charge).
 *
 * <p>Axon locks per aggregate id, so two {@link InitiatePaymentCommand} on the same
 * {@code invoiceId} are serialised and the second sees {@link InvoiceStatus#PAYMENT_IN_PROGRESS}.
 */
@Slf4j
@Aggregate
@AggregateRoot(type = "InvoiceAggregate")
@NoArgsConstructor
public class InvoiceAggregate {
    @AggregateIdentifier
    private String invoiceId;
    private String medicalFormId;
    private String transactionId;
    private InvoiceStatus status;
    private BigDecimal snapshotPrice;

    /**
     * Issues the invoice, or does nothing if it already exists.
     *
     * <p>Not a constructor and not guarded by an exception: the event that triggers this command can be
     * redelivered, and a duplicate must be a no-op the caller sees as success. Relying on the event store to
     * reject the second append does not work - the failure reaches the policy as a
     * {@code CommandExecutionException}, indistinguishable from any other handler error.
     */
    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(IssueInvoiceCommand command) {
        if (this.invoiceId != null) {
            log.debug("[InvoiceAggregate] Ignoring duplicate IssueInvoiceCommand for invoice {}", this.invoiceId);
            return;
        }

        AggregateLifecycle.apply(InvoiceCreatedEvent.builder()
                .invoiceId(command.invoiceId())
                .medicalFormId(command.medicalFormId())
                .snapshotPrice(command.snapshotPrice())
                .patientId(command.patientId())
                .packages(command.packages())
                .build());
    }

    @EventSourcingHandler
    public void on(InvoiceCreatedEvent event) {
        this.invoiceId = event.invoiceId();
        this.medicalFormId = event.medicalFormId();
        this.snapshotPrice = event.snapshotPrice();
        this.status = InvoiceStatus.PENDING_PAYMENT;
    }

    /**
     * Opens a payment. This is the only guard against double charging.
     *
     * <p>Idempotent: resending the {@code transactionId} that already holds the lock (client retry)
     * emits no new event and is not an error.
     */
    @CommandHandler
    public void handle(InitiatePaymentCommand command) {
        if (InvoiceStatus.PAYED.equals(this.status)) {
            throw new InvoiceAlreadyPaidException(this.invoiceId);
        }

        if (InvoiceStatus.PAYMENT_IN_PROGRESS.equals(this.status)) {
            if (Objects.equals(this.transactionId, command.transactionId())) {
                log.debug("[InvoiceAggregate] Ignoring duplicate InitiatePaymentCommand for transaction {}",
                        command.transactionId());
                return; // idempotent
            }
            throw new PaymentAlreadyInProgressException(this.invoiceId, this.transactionId);
        }

        AggregateLifecycle.apply(PaymentInitiatedEvent.builder()
                .invoiceId(command.invoiceId())
                .transactionId(command.transactionId())
                .paymentMethod(command.paymentMethod())
                .amount(command.amount())
                .build());
    }

    @EventSourcingHandler
    public void on(PaymentInitiatedEvent event) {
        this.transactionId = event.transactionId();
        this.status = InvoiceStatus.PAYMENT_IN_PROGRESS;
    }

    /**
     * Releases the lock after a failed or cancelled transaction so the patient can pay again.
     *
     * <p>Ignored when the lock belongs to a different transaction (a late IPN must not release the
     * running one) or the invoice is already paid.
     */
    @CommandHandler
    public void handle(ReleasePaymentCommand command) {
        if (!InvoiceStatus.PAYMENT_IN_PROGRESS.equals(this.status)) {
            log.debug("[InvoiceAggregate] Ignoring ReleasePaymentCommand: invoice {} is in state {}",
                    this.invoiceId, this.status);
            return;
        }
        if (!Objects.equals(this.transactionId, command.transactionId())) {
            log.warn("[InvoiceAggregate] Ignoring ReleasePaymentCommand from transaction {} - lock is held by {}",
                    command.transactionId(), this.transactionId);
            return;
        }

        AggregateLifecycle.apply(PaymentReleasedEvent.builder()
                .invoiceId(command.invoiceId())
                .transactionId(command.transactionId())
                .reason(command.reason())
                .build());
    }

    @EventSourcingHandler
    public void on(PaymentReleasedEvent event) {
        this.transactionId = null;
        this.status = InvoiceStatus.PENDING_PAYMENT;
    }

    /**
     * Marks the invoice paid.
     *
     * <p>Idempotent per {@code transactionId}: VNPay resends its IPN by design, so a second
     * confirmation from the SAME transaction is not an error. A DIFFERENT transaction is rejected -
     * never overwrite whoever actually paid.
     */
    @CommandHandler
    public void handle(MarkInvoicePaidCommand command) {
        if (InvoiceStatus.PAYED.equals(this.status)) {
            if (Objects.equals(this.transactionId, command.transactionId())) {
                log.debug("[InvoiceAggregate] Ignoring duplicate MarkInvoicePaidCommand for transaction {}",
                        command.transactionId());
                return; // idempotent
            }
            throw new InvoiceAlreadyPaidException(this.invoiceId);
        }

        AggregateLifecycle.apply(InvoicePaidEvent.builder()
                .invoiceId(command.invoiceId())
                .transactionId(command.transactionId())
                .build());
    }

    @EventSourcingHandler
    public void on(InvoicePaidEvent event) {
        this.transactionId = event.getTransactionId();
        this.status = InvoiceStatus.PAYED;
    }
}
