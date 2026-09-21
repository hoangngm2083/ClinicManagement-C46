package com.clinic.c46.booking.billing.application.query;

import lombok.Builder;

@Builder
public record ExistsTransactionOfInvoiceQuery(String invoiceId) {
}
