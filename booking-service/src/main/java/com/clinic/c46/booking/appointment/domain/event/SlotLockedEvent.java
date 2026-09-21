package com.clinic.c46.booking.appointment.domain.event;


import lombok.Builder;


@Builder
public record SlotLockedEvent(String bookingId, String slotId, String fingerprint, String name, String phone,
                              String email) {
}
