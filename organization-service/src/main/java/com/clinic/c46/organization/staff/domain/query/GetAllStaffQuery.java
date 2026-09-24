package com.clinic.c46.organization.staff.domain.query;

import com.clinic.c46.platform.starter.helper.SortDirection;
import lombok.Builder;

@Builder
public record GetAllStaffQuery(String keyword, String departmentId, Integer role, int page, int size, String sortBy,
                               SortDirection sort) {
}
