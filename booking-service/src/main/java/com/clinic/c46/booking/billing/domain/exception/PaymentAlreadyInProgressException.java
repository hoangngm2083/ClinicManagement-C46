package com.clinic.c46.booking.billing.domain.exception;

/** Another transaction is already running for this invoice - blocks double charging. */
public class PaymentAlreadyInProgressException extends IllegalStateException {

    private final String invoiceId;
    private final String inProgressTransactionId;

    public PaymentAlreadyInProgressException(String invoiceId, String inProgressTransactionId) {
        super(String.format("Hóa đơn (%s) đang có giao dịch (%s) chờ xử lý. Vui lòng thử lại sau.",
                invoiceId, inProgressTransactionId));
        this.invoiceId = invoiceId;
        this.inProgressTransactionId = inProgressTransactionId;
    }

    public String getInvoiceId() {
        return invoiceId;
    }

    public String getInProgressTransactionId() {
        return inProgressTransactionId;
    }
}
