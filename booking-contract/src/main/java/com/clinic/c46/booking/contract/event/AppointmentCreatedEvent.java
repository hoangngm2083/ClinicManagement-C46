package com.clinic.c46.booking.contract.event;


import lombok.Builder;

@Builder
public record AppointmentCreatedEvent(String appointmentId, String patientId, String slotId, String state,
                                      String patientName, String patientEmail) {
}
