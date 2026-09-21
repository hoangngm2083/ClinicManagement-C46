package com.clinic.c46.booking.appointment.domain.event;

import lombok.Builder;

@Builder
public record BookingCompletedEvent(String bookingId, String appointmentId, String patientId) {
}
