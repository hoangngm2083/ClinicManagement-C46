package com.clinic.c46.clinical.patient.application.port.in;

import com.clinic.c46.clinical.patient.application.dto.PatientInfo;
import java.util.List;
import java.util.Optional;

/** Patients as the other areas of clinical read them. */
public interface PatientReadService {
    /** A deleted patient is still found: examinations and invoices keep naming them. */
    Optional<PatientInfo> findById(String patientId);

    List<PatientInfo> findAllActive();

    /** Whether new work may be opened for this patient. */
    boolean isActive(String patientId);
}
