package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.event;

import com.clinic.c46.clinical.contract.event.PatientRegisteredEvent;
import com.clinic.c46.booking.appointment.application.port.in.PendingPatients;
import com.clinic.c46.booking.appointment.domain.command.AssignAppointmentPatientCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.springframework.stereotype.Component;

/** Finishes a booking once clinical holds its patient. */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("booking-temp-patient")
public class RelayedPatientHandler {

    private final PendingPatients pendingPatients;
    private final CommandGateway commandGateway;

    @EventHandler
    public void on(PatientRegisteredEvent event) {
        if (event.bookingId() == null) {
            return;
        }
        if (!event.patientId().equals(event.bookedPatientId())) {
            moveAppointment(event);
        }
        pendingPatients.discard(event.bookingId());
    }

    private void moveAppointment(PatientRegisteredEvent event) {
        try {
            commandGateway.sendAndWait(
                    new AssignAppointmentPatientCommand(event.appointmentId(), event.patientId()));
        } catch (AggregateNotFoundException e) {
            // Covers a deleted appointment too: nothing left to move.
            log.info("[RelayedPatientHandler] Appointment {} no longer exists", event.appointmentId());
        }
    }
}
