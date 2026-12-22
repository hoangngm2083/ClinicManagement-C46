package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.event;

import com.clinic.c46.clinical.contract.event.PatientRegisteredEvent;
import com.clinic.c46.booking.appointment.application.port.in.PendingPatients;
import com.clinic.c46.booking.appointment.domain.command.AssignAppointmentPatientCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class RelayedPatientHandlerTest {

    private final PendingPatients pendingPatients = mock(PendingPatients.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final RelayedPatientHandler handler = new RelayedPatientHandler(pendingPatients, commandGateway);

    @Test
    @DisplayName("A person clinical already knew moves the appointment to the existing patient")
    void movesTheAppointment() {
        handler.on(new PatientRegisteredEvent("known", "temporary", "booking-1", "appointment-1"));

        verify(commandGateway).sendAndWait(new AssignAppointmentPatientCommand("appointment-1", "known"));
        verify(pendingPatients).discard("booking-1");
    }

    @Test
    @DisplayName("A new patient keeps the booked id and only the temporary row goes")
    void keepsTheNewPatient() {
        handler.on(new PatientRegisteredEvent("p1", "p1", "booking-1", "appointment-1"));

        verifyNoInteractions(commandGateway);
        verify(pendingPatients).discard("booking-1");
    }

    @Test
    @DisplayName("A registration that did not come from a booking is ignored")
    void ignoresOtherRegistrations() {
        handler.on(new PatientRegisteredEvent("p1", null, null, null));

        verifyNoInteractions(commandGateway, pendingPatients);
    }
}
