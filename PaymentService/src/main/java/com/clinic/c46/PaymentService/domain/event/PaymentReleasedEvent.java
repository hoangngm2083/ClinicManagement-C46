package com.clinic.c46.PaymentService.domain.event;

import lombok.Builder;

/** The payment lock was released; the invoice can be paid again. */
@Builder
public record PaymentReleasedEvent(String invoiceId, String transactionId, String reason) {
}
