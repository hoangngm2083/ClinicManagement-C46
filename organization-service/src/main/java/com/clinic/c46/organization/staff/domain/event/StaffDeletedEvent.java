package com.clinic.c46.organization.staff.domain.event;


import lombok.Builder;

@Builder
public record StaffDeletedEvent(String staffId) {
}
