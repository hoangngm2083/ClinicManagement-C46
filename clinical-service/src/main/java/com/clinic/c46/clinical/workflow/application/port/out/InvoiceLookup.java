package com.clinic.c46.clinical.workflow.application.port.out;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The invoice behind a reception payment item, which booking owns.
 *
 * <p>Named after the question rather than after Axon so the application never learns that the answer arrives over a
 * query bus; the adapter under {@code infrastructure/adapter/external/booking} is the only place that knows.
 */
public interface InvoiceLookup {

    CompletableFuture<Optional<InvoiceDetailsDto>> findDetailsById(String invoiceId);
}
