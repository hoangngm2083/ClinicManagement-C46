package com.clinic.c46.clinical.patient.application.service;

import com.clinic.c46.clinical.patient.application.dto.BookedPatient;
import com.clinic.c46.clinical.patient.application.dto.PatientInput;
import com.clinic.c46.clinical.patient.application.port.out.PatientIdentityRepository;
import com.clinic.c46.clinical.patient.domain.command.RegisterPatientCommand;
import com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection.PatientIdentity;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PatientServiceImplTest {

    private static final String KEY = "nguyễn văn a|0900000000";

    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final PatientIdentityRepository identities = mock(PatientIdentityRepository.class);
    private final PatientServiceImpl service = new PatientServiceImpl(commandGateway, identities);

    @Test
    @DisplayName("Registering a known name and phone number returns the existing patient")
    void reusesTheExistingPatient() {
        PatientIdentity identity = mock(PatientIdentity.class);
        when(identity.getPatientId()).thenReturn("existing");
        when(identities.findById(KEY)).thenReturn(Optional.of(identity));

        String id = service.register(new PatientInput("  NGUYỄN  Văn A ", "a@example.com", "+84 900-000-000"));

        assertThat(id).isEqualTo("existing");
    }

    @Test
    @DisplayName("A booking of a known person is registered on the existing patient")
    void attachesTheBookingToTheExistingPatient() {
        PatientIdentity identity = mock(PatientIdentity.class);
        when(identity.getPatientId()).thenReturn("existing");
        when(identities.findById(KEY)).thenReturn(Optional.of(identity));

        service.registerFromBooking(new BookedPatient("temporary", "booking-1", "appointment-1"),
                new PatientInput("Nguyễn Văn A", "a@example.com", "0900000000"));

        verify(commandGateway).sendAndWait(new RegisterPatientCommand("existing", "Nguyễn Văn A",
                "0900000000", "a@example.com", "temporary", "booking-1", "appointment-1"));
    }

    @Test
    @DisplayName("Without a phone number nobody is matched")
    void noPhoneNoMatch() {
        assertThat(service.findIdByIdentity("Nguyễn Văn A", " ")).isEmpty();
    }
}
