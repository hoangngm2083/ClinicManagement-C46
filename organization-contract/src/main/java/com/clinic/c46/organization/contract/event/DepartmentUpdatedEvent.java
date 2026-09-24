package com.clinic.c46.organization.contract.event;

import lombok.Builder;

@Builder
public record DepartmentUpdatedEvent(String departmentId, String name, String description

) {

}
