package com.clinic.c46.booking.contract.event;

import lombok.Builder;

/**
 * A booking finished successfully: the seat is held, the patient exists and the appointment is created.
 *
 * <p>Published in the contract because it is the point at which other contexts may act on the booking - notably
 * the confirmation email. {@code AppointmentCreatedEvent} is too early: the saga can still roll the whole booking
 * back after it, which would leave the patient holding a confirmation for an appointment that no longer exists.
 */
@Builder
public record BookingCompletedEvent(String bookingId, String appointmentId, String patientId, String name, String phone,
                                    String email) {
}
