package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.appointment.application.port.out.PatientDirectory;
import com.clinic.c46.booking.appointment.application.service.AppointmentContractReader;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.query.GetAppointmentDetailsByIdQuery;
import com.clinic.c46.clinical.contract.dto.PatientDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AppointmentQueryHandlerTest {

    private final AppointmentContractReader reader = mock(AppointmentContractReader.class);
    private final PatientDirectory patients = mock(PatientDirectory.class);
    private final AppointmentQueryHandler handler = new AppointmentQueryHandler(reader, patients);

    @Test
    @DisplayName("The email stored on the appointment is used without asking clinical")
    void usesTheStoredEmail() {
        AppointmentView view = view("an@example.com");

        handler.handle(new GetAppointmentDetailsByIdQuery("appt-1"));

        verify(reader).toContract(view, "an@example.com");
        verifyNoInteractions(patients);
    }

    @Test
    @DisplayName("An appointment stored without an email takes it from clinical")
    void asksClinicalForAMissingEmail() {
        AppointmentView view = view(null);
        when(patients.findById("patient-1")).thenReturn(Optional.of(
                new PatientDto("patient-1", "An", "an@example.com", "0900000000", true)));

        handler.handle(new GetAppointmentDetailsByIdQuery("appt-1"));

        verify(reader).toContract(view, "an@example.com");
    }

    private AppointmentView view(String email) {
        AppointmentView view = mock(AppointmentView.class);
        when(view.getPatientId()).thenReturn("patient-1");
        when(view.getPatientEmail()).thenReturn(email);
        when(reader.findView("appt-1")).thenReturn(Optional.of(view));
        when(reader.toContract(any(), any())).thenReturn(AppointmentDetailsDto.builder().id("appt-1").build());
        return view;
    }
}
