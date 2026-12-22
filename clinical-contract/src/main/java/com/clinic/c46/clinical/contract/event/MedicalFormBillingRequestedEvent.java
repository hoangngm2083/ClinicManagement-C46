package com.clinic.c46.clinical.contract.event;

import java.math.BigDecimal;
import java.util.Set;
import lombok.Builder;

/**
 * Clinical asks booking to bill a medical form. {@code invoiceId} is the id the medical form already carries
 * (see {@code MedicalFormCreatedEvent}), not a new one: the form's {@code invoice_id} column is what the payment
 * queue later looks the invoice up by, so booking must use this id rather than mint its own. Being taken from a
 * stored event also makes it stable across a redelivery of this one.
 */
@Builder
public record MedicalFormBillingRequestedEvent(String medicalFormId, String invoiceId, BigDecimal snapshotPrice,
                                               String patientId, Set<String> packageIds) {
}
