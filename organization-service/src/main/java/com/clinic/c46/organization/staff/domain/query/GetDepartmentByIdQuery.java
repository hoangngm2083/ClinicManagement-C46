package com.clinic.c46.organization.staff.domain.query;


import lombok.Builder;

@Builder
public record GetDepartmentByIdQuery(String departmentId) {
}
