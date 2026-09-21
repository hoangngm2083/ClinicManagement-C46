package com.clinic.c46.booking.billing.domain.exception;

/** The invoice was already paid by another transaction. */
public class InvoiceAlreadyPaidException extends IllegalStateException {
    public InvoiceAlreadyPaidException(String invoiceId) {
        super(String.format("Hóa đơn (%s) đã được thanh toán", invoiceId));
    }
}
