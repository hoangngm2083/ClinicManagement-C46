package com.clinic.c46.clinical.application.port.out;

import java.util.concurrent.CompletableFuture;

/**
 * Whether a staff member exists, which the organization context owns. Advisory only: it can go stale between the
 * check and the write.
 *
 * <p>Lives outside {@code examination} and {@code workflow} because both ask the same question - two copies of it
 * meant two adapters with the same simple name, and Spring refuses to start with two unnamed beans of one name.
 */
public interface StaffDirectory {

    CompletableFuture<Boolean> exists(String staffId);

    /** Blocking form, for a caller that has nothing else to do while it waits. */
    default boolean existsNow(String staffId) {
        return Boolean.TRUE.equals(exists(staffId).join());
    }
}
