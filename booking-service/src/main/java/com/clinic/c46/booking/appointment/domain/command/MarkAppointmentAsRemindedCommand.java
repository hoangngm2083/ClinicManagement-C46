package com.clinic.c46.booking.appointment.domain.command;

import lombok.Builder;
import lombok.Data;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Data
@Builder
public final class MarkAppointmentAsRemindedCommand {
    @TargetAggregateIdentifier
    private String appointmentId;
}
