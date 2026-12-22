package com.clinic.c46.booking.billing.application.port.out;

import com.clinic.c46.clinical.contract.dto.PatientDto;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Contact details to print with an invoice; clinical owns them. */
public interface PatientContactLookup {
    CompletableFuture<Optional<PatientDto>> findContact(String patientId);
}
