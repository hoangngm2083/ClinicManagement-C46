package com.clinic.c46.booking.catalog.application.port.out;

import java.util.Set;

/** Which of these department ids exist, which identity owns. Asked in one batch so a bulk import stays one round trip. */
public interface DepartmentDirectory {

    Set<String> existingIds(Set<String> departmentIds);
}
