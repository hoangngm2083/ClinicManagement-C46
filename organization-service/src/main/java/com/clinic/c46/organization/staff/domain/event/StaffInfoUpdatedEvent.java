package com.clinic.c46.organization.staff.domain.event;

import com.clinic.c46.organization.contract.enums.Role;
import lombok.Builder;

@Builder
public record StaffInfoUpdatedEvent(String staffId, String name, String phone, String description, String image,
                                    Role role, String eSignature, String departmentId) {
}
