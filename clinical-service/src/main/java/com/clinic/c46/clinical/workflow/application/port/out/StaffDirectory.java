package com.clinic.c46.clinical.workflow.application.port.out;

/** Whether a staff member exists, which the organization context owns. Advisory only: it can go stale between the check and the write. */
public interface StaffDirectory {
    boolean existsNow(String staffId);
}
