package com.clinic.c46.booking.billing.application.query;

import com.clinic.c46.booking.billing.domain.aggregate.TransactionStatus;
import lombok.Builder;

import java.util.Set;

@Builder
public record GetAllTransactionsQuery(
        String invoiceId,
        Set<TransactionStatus> statuses
) {
}
