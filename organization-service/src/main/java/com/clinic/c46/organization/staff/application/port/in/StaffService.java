package com.clinic.c46.organization.staff.application.port.in;

import com.clinic.c46.organization.staff.application.dto.CreateStaffInput;
import com.clinic.c46.organization.staff.application.dto.UpdateStaffInput;
import com.clinic.c46.organization.staff.domain.valueObject.DayOff;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

public interface StaffService {
    CompletableFuture<String> createStaff(CreateStaffInput input);

    CompletableFuture<Void> updateStaff(String staffId, UpdateStaffInput input);

    CompletableFuture<Void> requestDayOff(String staffId, Set<DayOff> dayOffs);

    CompletableFuture<Void> deleteStaff(String staffId);
}
