package com.clinic.c46.clinical.workflow.application.port.out;

/** Whether a staff member exists, which identity owns. Advisory only, same as {@link PatientDirectory}. */
public interface StaffDirectory {

    boolean exists(String staffId);
}
