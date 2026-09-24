package com.clinic.c46.organization.staff.application.port.out;

import java.util.Optional;

/**
 * How many medical forms are still queued for a department, which clinical owns.
 *
 * <p>Asked instead of replicated because it is a rare question that must be fresh: it is the last check before a
 * department is deleted. An empty answer means clinical could not tell us, which is not the same as zero.
 */
public interface DepartmentQueues {

    Optional<Long> sizeOf(String departmentId);
}
