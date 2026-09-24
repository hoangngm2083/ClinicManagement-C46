package com.clinic.c46.organization.contract.event;

import lombok.Builder;

@Builder
public record DepartmentCreatedEvent(

        String departmentId, String departmentName, String description) {

}
