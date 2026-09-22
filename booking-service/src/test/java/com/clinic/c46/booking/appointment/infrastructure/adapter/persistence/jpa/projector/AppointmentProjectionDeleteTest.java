package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.MedicalPackageRepViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.event.AppointmentDeletedEvent;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AppointmentProjectionDeleteTest {

    @Test
    @DisplayName("AppointmentDeletedEvent removes the appointment row and touches nothing else")
    void deletedEventRemovesTheRow() {
        AppointmentViewRepository appointments = mock(AppointmentViewRepository.class);
        AppointmentProjection projection = new AppointmentProjection(appointments,
                mock(SlotViewRepository.class), mock(MedicalPackageRepViewRepository.class),
                mock(PatientReadService.class));

        projection.on(new AppointmentDeletedEvent("appointment-1"));

        verify(appointments).deleteById("appointment-1");
        verifyNoMoreInteractions(appointments);
    }
}
