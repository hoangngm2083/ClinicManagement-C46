package com.clinic.c46.booking.billing.domain.query;

import lombok.Builder;

@Builder
public record ExistsTransactionOfInvoiceQuery(String invoiceId) {
}
