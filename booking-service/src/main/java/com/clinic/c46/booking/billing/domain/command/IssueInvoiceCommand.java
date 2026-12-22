package com.clinic.c46.booking.billing.domain.command;

import java.math.BigDecimal;
import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

/**
 * Internal to booking - dispatched only by {@code MedicalFormBillingPolicy} in reaction to clinical's
 * {@code MedicalFormBillingRequestedEvent}, which carries the {@code invoiceId} the medical form already holds.
 * A redelivered event therefore sends this command twice with the same target id, and the aggregate treats the
 * second one as a no-op instead of billing the same form twice.
 */
@Builder
public record IssueInvoiceCommand(
        @TargetAggregateIdentifier String invoiceId, String medicalFormId, BigDecimal snapshotPrice) {
}
