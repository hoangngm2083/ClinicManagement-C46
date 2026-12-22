package com.clinic.c46.clinical.patient.application.port.in;

import com.clinic.c46.clinical.patient.application.dto.BookedPatient;
import com.clinic.c46.clinical.patient.application.dto.PatientInput;
import java.util.Optional;

public interface PatientService {
    /** @return the id of the patient: the existing one when this name and phone number are already known */
    String register(PatientInput input);

    /** The booking may have made up its id; a person already known keeps the existing record. */
    void registerFromBooking(BookedPatient booked, PatientInput input);

    Optional<String> findIdByIdentity(String name, String phone);

    void deletePatient(String patientId);
}
