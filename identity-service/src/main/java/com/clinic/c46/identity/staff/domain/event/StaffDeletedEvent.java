package com.clinic.c46.identity.staff.domain.event;


import lombok.Builder;

@Builder
public record StaffDeletedEvent(String staffId) {
}
