package com.clinic.c46.identity.staff.domain.query;

import lombok.Builder;

@Builder
public record FindStaffScheduleQuery(int month, int year) {
}
