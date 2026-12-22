package com.clinic.c46.booking.patient.application.port.in;

import com.clinic.c46.booking.patient.application.dto.PatientInfo;

import java.util.List;
import java.util.Optional;

/**
 * Patients as the rest of this service reads them.
 *
 * <p>The other areas of booking call this directly instead of asking the query bus: same process, same database, so a
 * bus round trip would only buy a serialization hop and a second thread to block on.
 */
public interface PatientReadService {

    Optional<PatientInfo> findById(String patientId);

    List<PatientInfo> findAllActive();

    /** A deleted patient still counts: its row stays for the records that name it. */
    boolean exists(String patientId);
}
