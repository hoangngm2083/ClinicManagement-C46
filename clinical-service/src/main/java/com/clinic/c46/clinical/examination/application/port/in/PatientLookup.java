package com.clinic.c46.clinical.examination.application.port.in;

/** Whether a patient is known here. Advisory only: it can go stale between the check and the write. */
public interface PatientLookup {
    boolean exists(String patientId);
}
