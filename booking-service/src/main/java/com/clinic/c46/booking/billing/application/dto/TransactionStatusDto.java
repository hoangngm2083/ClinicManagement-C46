package com.clinic.c46.booking.billing.application.dto;

import lombok.Builder;

@Builder

public record TransactionStatusDto(String transactionId, String invoiceId, String status) {
}
