package com.clinic.c46.clinical.workflow.application.port.out;

/** Whether a patient exists, which booking owns. Advisory only: it can go stale between the check and the write. */
public interface PatientDirectory {

    boolean exists(String patientId);
}
