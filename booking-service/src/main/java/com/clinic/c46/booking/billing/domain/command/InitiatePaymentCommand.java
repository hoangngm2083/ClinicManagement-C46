package com.clinic.c46.booking.billing.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.math.BigDecimal;

/**
 * Asks InvoiceAggregate for permission to open a payment.
 *
 * <p>Must be sent BEFORE {@link CreateTransactionCommand}. The aggregate is the real consistency
 * boundary: Axon locks per aggregate id, so two commands on the same {@code invoiceId} are
 * serialised and the second one is rejected.
 */
@Builder
public record InitiatePaymentCommand(@TargetAggregateIdentifier String invoiceId, String transactionId,
                                     String paymentMethod, BigDecimal amount) {
}
