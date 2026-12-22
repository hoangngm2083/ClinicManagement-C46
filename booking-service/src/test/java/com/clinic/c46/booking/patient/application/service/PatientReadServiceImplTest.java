package com.clinic.c46.booking.patient.application.service;

import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.out.PatientViewRepository;
import com.clinic.c46.booking.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PatientReadServiceImplTest {

    private final PatientViewRepository repository = mock(PatientViewRepository.class);
    private final PatientReadServiceImpl service =
            new PatientReadServiceImpl(repository, mock(SpecificationBuilder.class));

    @Test
    @DisplayName("A patient is read with every contact field")
    void readsAllFields() {
        PatientView view = mock(PatientView.class);
        when(view.getId()).thenReturn("p1");
        when(view.getName()).thenReturn("An");
        when(view.getEmail()).thenReturn("an@example.com");
        when(view.getPhone()).thenReturn("0900000000");
        when(repository.findById("p1")).thenReturn(Optional.of(view));

        assertThat(service.findById("p1")).contains(new PatientInfo("p1", "An", "an@example.com", "0900000000"));
    }

    @Test
    @DisplayName("A patient exists as long as its row does")
    void existsByRow() {
        when(repository.existsById("p1")).thenReturn(true);

        assertThat(service.exists("p1")).isTrue();
        assertThat(service.exists("unknown")).isFalse();
    }
}
