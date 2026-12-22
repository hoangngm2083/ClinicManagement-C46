package com.clinic.c46.booking.appointment.domain.event;

public record AppointmentPatientChangedEvent(String appointmentId, String patientId) {
}
