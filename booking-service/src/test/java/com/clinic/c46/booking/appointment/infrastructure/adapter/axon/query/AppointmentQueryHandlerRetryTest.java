package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.appointment.application.service.AppointmentContractReader;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.query.GetAppointmentDetailsByIdQuery;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.retry.annotation.EnableRetry;

class AppointmentQueryHandlerRetryTest {

    private static final int MAX_ATTEMPTS = 3;

    private AnnotationConfigApplicationContext context;
    private AppointmentQueryHandler handler;
    private PatientReadService patientReadService;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        Map<String, Object> props = new HashMap<>();
        props.put("retry.maxAttempts", MAX_ATTEMPTS);
        props.put("retry.maxDelay", 10);
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", props));
        context.register(Config.class);
        context.refresh();

        handler = context.getBean(AppointmentQueryHandler.class);
        patientReadService = context.getBean(PatientReadService.class);
        AppointmentContractReader reader = context.getBean(AppointmentContractReader.class);

        AppointmentView view = mock(AppointmentView.class);
        when(view.getPatientId()).thenReturn("patient-1");
        when(reader.findView("appt-1")).thenReturn(Optional.of(view));
        when(reader.toContract(any(), any())).thenReturn(AppointmentDetailsDto.builder().id("appt-1").build());
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    @DisplayName("A patient that is not readable yet is retried and the details are returned once it appears")
    void retriesUntilThePatientAppears() {
        PatientInfo patient = new PatientInfo("patient-1", "Nguyen Van A", "a@example.com", "0900000000");
        when(patientReadService.findById("patient-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(patient));

        Optional<AppointmentDetailsDto> result = handler.handle(new GetAppointmentDetailsByIdQuery("appt-1"));

        assertThat(result).isPresent();
        verify(patientReadService, times(2)).findById("patient-1");
    }

    @Test
    @DisplayName("A patient that never appears is tried maxAttempts times and then answered as empty")
    void givesUpAfterMaxAttempts() {
        when(patientReadService.findById("patient-1")).thenReturn(Optional.empty());

        Optional<AppointmentDetailsDto> result = handler.handle(new GetAppointmentDetailsByIdQuery("appt-1"));

        assertThat(result).isEmpty();
        verify(patientReadService, times(MAX_ATTEMPTS)).findById("patient-1");
    }

    @Configuration
    @EnableRetry
    static class Config {
        @Bean
        PatientReadService patientReadService() {
            return mock(PatientReadService.class);
        }

        @Bean
        AppointmentContractReader appointmentContractReader() {
            return mock(AppointmentContractReader.class);
        }

        @Bean
        AppointmentQueryHandler appointmentQueryHandler(AppointmentContractReader reader, PatientReadService patients) {
            return new AppointmentQueryHandler(reader, patients);
        }
    }
}
