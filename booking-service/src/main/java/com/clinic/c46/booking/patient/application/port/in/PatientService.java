package com.clinic.c46.booking.patient.application.port.in;

import com.clinic.c46.booking.patient.application.dto.CreatePatientInput;

public interface PatientService {

    /** @return the id of the new patient, decided here rather than by the caller */
    String createPatient(CreatePatientInput input);

    void deletePatient(String patientId);
}
