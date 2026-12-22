package com.clinic.c46.booking.patient.infrastructure.adapter.axon.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.PatientDto;
import com.clinic.c46.booking.patient.domain.query.FindPatientByIdQuery;
import com.clinic.c46.booking.patient.domain.query.GetPatientByIdQuery;
import com.clinic.c46.booking.patient.application.port.out.PatientViewRepository;
import com.clinic.c46.booking.patient.application.service.PatientReadServiceImpl;
import com.clinic.c46.booking.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatientQueryHandlerTest {

    private PatientQueryHandler handler;

    @BeforeEach
    void setUp() {
        PatientViewRepository repository = mock(PatientViewRepository.class);
        PatientView view = mock(PatientView.class);
        when(view.getId()).thenReturn("patient-1");
        when(view.getName()).thenReturn("Nguyen Van A");
        when(view.getEmail()).thenReturn("a@example.com");
        when(view.getPhone()).thenReturn("0900000000");
        when(repository.findById("patient-1")).thenReturn(Optional.of(view));
        when(repository.findById("missing")).thenReturn(Optional.empty());

        handler = new PatientQueryHandler(repository,
                new PatientReadServiceImpl(repository, mock(SpecificationBuilder.class)));
    }

    @Test
    @DisplayName("Both patient queries answer with every field, including the phone number")
    void bothQueriesCarryThePhone() {
        PatientDto required = handler.handle(new GetPatientByIdQuery("patient-1"));
        Optional<PatientDto> optional = handler.handle(new FindPatientByIdQuery("patient-1"));

        assertThat(required.phone()).isEqualTo("0900000000");
        assertThat(optional).contains(required);
    }

    @Test
    @DisplayName("An unknown patient is an error for the required query and an empty answer for the optional one")
    void unknownPatient() {
        assertThatThrownBy(() -> handler.handle(new GetPatientByIdQuery("missing")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(handler.handle(new FindPatientByIdQuery("missing"))).isEmpty();
    }
}
