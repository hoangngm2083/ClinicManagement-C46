package com.clinic.c46.booking.appointment.domain.valueObject;

import lombok.Builder;

@Builder
public record LockedSlot(String fingerprint, String bookingId) {
}
