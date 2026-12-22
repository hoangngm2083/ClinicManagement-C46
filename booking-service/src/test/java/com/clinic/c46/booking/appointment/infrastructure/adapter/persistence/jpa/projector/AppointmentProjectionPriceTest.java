package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import com.clinic.c46.booking.contract.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppointmentProjectionPriceTest {

    @Test
    @DisplayName("A replay keeps the price taken the first time, not today's catalog price")
    void keepsTheFirstPrice() {
        AppointmentViewRepository appointments = mock(AppointmentViewRepository.class);
        SlotViewRepository slots = mock(SlotViewRepository.class);
        PackageLookup packages = mock(PackageLookup.class);
        PatientReadService patients = mock(PatientReadService.class);
        when(slots.findById("slot-1"))
                .thenReturn(Optional.of(new SlotView("slot-1", "pkg-1", 0, 10, LocalDate.of(2026, 1, 1))));
        when(packages.find("pkg-1"))
                .thenReturn(Optional.of(new PackageSummary("pkg-1", "Goi", BigDecimal.valueOf(150), 2, Set.of())));
        when(patients.findById("pat-1"))
                .thenReturn(Optional.of(new PatientInfo("pat-1", "An", "an@example.com", "0900000000")));
        when(appointments.findById("appointment-1")).thenReturn(Optional.of(AppointmentView.builder()
                .id("appointment-1")
                .snapshotPrice(BigDecimal.valueOf(100))
                .snapshotPriceVersion(1)
                .build()));

        new AppointmentProjection(appointments, slots, packages, patients)
                .on(new AppointmentCreatedEvent("appointment-1", "pat-1", "slot-1", "CREATED"));

        ArgumentCaptor<AppointmentView> saved = ArgumentCaptor.forClass(AppointmentView.class);
        verify(appointments).save(saved.capture());
        assertThat(saved.getValue().getSnapshotPrice()).isEqualByComparingTo("100");
        assertThat(saved.getValue().getSnapshotPriceVersion()).isEqualTo(1);
    }
}
