package com.clinic.c46.booking.appointment.domain.event;


import lombok.Builder;

@Builder
public record LockedSlotReleasedEvent(
        String slotId,
        String fingerprint
        ) {
}
