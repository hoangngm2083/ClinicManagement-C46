package com.clinic.c46.booking.billing.domain.aggregate;

import lombok.RequiredArgsConstructor;

/**
 * Invoice status.
 *
 * <p>{@code PAYMENT_IN_PROGRESS} is the lock {@code InvoiceAggregate} holds while a transaction
 * is running, so two concurrent requests cannot both open a payment for the same invoice.
 */
@RequiredArgsConstructor
public enum InvoiceStatus {
    PENDING_PAYMENT(0), PAYED(1), PAYMENT_IN_PROGRESS(2);
    private final int value;
}
