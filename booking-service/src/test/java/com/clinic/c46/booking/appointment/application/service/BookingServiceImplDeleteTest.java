package com.clinic.c46.booking.appointment.application.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.domain.command.DeleteAppointmentCommand;
import com.clinic.c46.booking.appointment.application.port.out.PatientDirectory;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BookingServiceImplDeleteTest {

    private CommandGateway commandGateway;
    private AppointmentViewRepository appointments;
    private BookingServiceImpl service;

    @BeforeEach
    void setUp() {
        commandGateway = mock(CommandGateway.class);
        appointments = mock(AppointmentViewRepository.class);
        service = new BookingServiceImpl(commandGateway, mock(QueryGateway.class), appointments,
                mock(PatientDirectory.class));
    }

    @Test
    @DisplayName("Deleting an existing appointment sends DeleteAppointmentCommand and never writes the read model")
    void deleteGoesThroughTheCommandSide() {
        when(appointments.existsById("appointment-1")).thenReturn(true);

        service.deleteAppointment("appointment-1");

        verify(commandGateway).sendAndWait(new DeleteAppointmentCommand("appointment-1"));
        verify(appointments).existsById("appointment-1");
        org.mockito.Mockito.verifyNoMoreInteractions(appointments, commandGateway);
    }

    @Test
    @DisplayName("Deleting an unknown appointment is a no-op so DELETE stays idempotent")
    void deleteOfUnknownAppointmentDoesNothing() {
        when(appointments.existsById("missing")).thenReturn(false);

        service.deleteAppointment("missing");

        verifyNoInteractions(commandGateway);
    }
}
