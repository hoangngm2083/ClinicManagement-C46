package com.clinic.c46.booking.billing.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

/**
 * Releases the payment lock when a transaction fails or is cancelled, so the patient can retry.
 */
@Builder
public record ReleasePaymentCommand(@TargetAggregateIdentifier String invoiceId, String transactionId,
                                    String reason) {
}
