package com.clinic.c46.booking.billing.domain.command;

import java.math.BigDecimal;
import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

/**
 * Internal to booking - dispatched only by {@code MedicalFormBillingPolicy} in reaction to clinical's
 * {@code MedicalFormBillingRequestedEvent}. {@code invoiceId} is derived deterministically from
 * {@code medicalFormId}, so a redelivered event sends this command twice with the same target id; the
 * aggregate it targets rejects the second one instead of billing the same form twice.
 */
@Builder
public record IssueInvoiceCommand(
        @TargetAggregateIdentifier String invoiceId, String medicalFormId, BigDecimal snapshotPrice) {
}
