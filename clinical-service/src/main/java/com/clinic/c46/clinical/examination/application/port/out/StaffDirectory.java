package com.clinic.c46.clinical.examination.application.port.out;

import java.util.concurrent.CompletableFuture;

/** Whether a staff member exists, which the organization context owns. Advisory only: it can go stale between the check and the write. */
public interface StaffDirectory {
    CompletableFuture<Boolean> exists(String staffId);
}
