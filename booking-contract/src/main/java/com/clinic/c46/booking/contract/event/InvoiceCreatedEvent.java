package com.clinic.c46.booking.contract.event;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

/**
 * {@code patientId} and {@code packages} are the invoice as it was issued, so rebuilding the read model never
 * reads today's catalog price. Both are null on events stored before they were added.
 */
@Builder
public record InvoiceCreatedEvent(String invoiceId, String medicalFormId, BigDecimal snapshotPrice,
                                  String patientId, List<PackageSnapshot> packages) {

    public record PackageSnapshot(String id, String name, BigDecimal price, int priceVersion) {
    }
}
