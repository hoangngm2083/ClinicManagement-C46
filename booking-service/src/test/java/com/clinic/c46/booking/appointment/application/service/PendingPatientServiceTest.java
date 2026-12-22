package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.appointment.application.port.out.PatientDirectory;
import com.clinic.c46.booking.appointment.application.port.out.TempPatientRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.TempPatient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PendingPatientServiceTest {

    private static final String KEY = "nguyen van a|0900000000";

    private final TempPatientRepository tempPatients = mock(TempPatientRepository.class);
    private final PatientDirectory directory = mock(PatientDirectory.class);
    private final PendingPatientService service = new PendingPatientService(tempPatients, directory);

    @Test
    @DisplayName("A patient clinical already knows keeps their id and nothing is held in booking")
    void usesTheKnownPatient() {
        when(directory.findIdByIdentity("Nguyen Van A", "0900000000")).thenReturn(Optional.of("known"));

        assertThat(service.resolve("booking-1", "Nguyen Van A", "0900000000", "new")).isEqualTo("known");
        verify(tempPatients, never()).save(any());
    }

    @Test
    @DisplayName("A second pending booking of the same person gets the same id and its own row")
    void reusesThePendingId() {
        when(tempPatients.findFirstByIdentityKey(KEY))
                .thenReturn(Optional.of(new TempPatient("booking-1", KEY, "held", LocalDateTime.now())));

        assertThat(service.resolve("booking-2", "Nguyen  Van A", "+84 900 000 000", "new")).isEqualTo("held");

        ArgumentCaptor<TempPatient> saved = ArgumentCaptor.forClass(TempPatient.class);
        verify(tempPatients).save(saved.capture());
        assertThat(saved.getValue().getBookingId()).isEqualTo("booking-2");
        verifyNoInteractions(directory);
    }

    @Test
    @DisplayName("An unknown person gets the new id, held until clinical takes it over")
    void holdsANewId() {
        assertThat(service.resolve("booking-1", "Nguyen Van A", "0900000000", "new")).isEqualTo("new");
        verify(tempPatients).save(any());
    }

    @Test
    @DisplayName("A booking goes on under a new id when clinical cannot be asked")
    void booksWhenClinicalCannotBeAsked() {
        when(directory.findIdByIdentity(any(), any())).thenThrow(new IllegalStateException("down"));

        assertThat(service.resolve("booking-1", "Nguyen Van A", "0900000000", "new")).isEqualTo("new");
        verify(tempPatients).save(any());
    }
}
