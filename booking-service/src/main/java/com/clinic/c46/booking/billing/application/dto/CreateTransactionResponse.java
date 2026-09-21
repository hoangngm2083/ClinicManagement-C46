package com.clinic.c46.booking.billing.application.dto;

import lombok.Builder;

@Builder
public record CreateTransactionResponse(String transactionId, String paymentUrl) {
}
