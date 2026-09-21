package com.clinic.c46.booking.billing.domain.aggregate;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum TransactionStatus {
    PENDING(0), SUCCEEDED(1), FAILED(2);
    private final int value;
}
