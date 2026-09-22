package com.clinic.c46.booking.appointment.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record DeleteAppointmentCommand(@TargetAggregateIdentifier String appointmentId) {
}
