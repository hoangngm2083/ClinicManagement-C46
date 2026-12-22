package com.clinic.c46.booking.appointment.application.port.out;

import com.clinic.c46.clinical.contract.dto.PatientDto;
import java.util.List;
import java.util.Optional;

/** What booking needs to ask about patients, who are owned by clinical. */
public interface PatientDirectory {
    Optional<String> findIdByIdentity(String name, String phone);

    Optional<PatientDto> findById(String patientId);

    List<PatientDto> findAllActive();
}
