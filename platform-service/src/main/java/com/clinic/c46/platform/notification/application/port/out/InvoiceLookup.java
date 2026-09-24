package com.clinic.c46.platform.notification.application.port.out;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;

import java.util.Optional;

/** The invoice a receipt email is about, which booking owns. Empty means "not yet", same as {@link AppointmentLookup}. */
public interface InvoiceLookup {

    Optional<InvoiceDetailsDto> findDetailsById(String invoiceId);
}
