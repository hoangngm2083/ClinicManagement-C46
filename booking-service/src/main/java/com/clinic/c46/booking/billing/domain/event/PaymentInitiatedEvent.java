package com.clinic.c46.booking.billing.domain.event;

import lombok.Builder;

import java.math.BigDecimal;

/** The invoice is now locked to one specific transaction. */
@Builder
public record PaymentInitiatedEvent(String invoiceId, String transactionId, String paymentMethod,
                                    BigDecimal amount) {
}
