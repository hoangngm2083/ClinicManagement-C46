package com.clinic.c46.booking.appointment.domain.command;


import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Builder
public record CreateAppointmentCommand(@TargetAggregateIdentifier String appointmentId, String patientId,
                                       String slotId, String patientName, String patientEmail) {
}
