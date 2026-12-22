package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;


import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.domain.event.AppointmentDeletedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentPatientChangedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentStateUpdatedEvent;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import com.clinic.c46.booking.contract.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.contract.event.AppointmentRemindedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.booking.appointment.application.listener")
public class AppointmentProjection {

    private final AppointmentViewRepository appointmentRepository;
    private final SlotViewRepository slotViewRepository;
    private final PackageLookup packageLookup;

    @EventHandler
    public void on(AppointmentDeletedEvent event) {
        appointmentRepository.deleteById(event.appointmentId());
    }

    @EventHandler
    public void on(AppointmentCreatedEvent event) {

        log.debug("Processing AppointmentCreatedEvent: {}", event);

        SlotView slotView = slotViewRepository.findById(event.slotId())
                .orElseThrow(() -> new IllegalStateException("Slot not found yet for event: " + event.slotId()));

        PackageSummary medicalPackage = packageLookup.find(slotView.getMedicalPackageId())
                .orElseThrow(() -> new IllegalStateException(
                        "MedicalPackage not available yet for slot: " + slotView.getMedicalPackageId()));

        // Keep the price taken the first time: a replay must not re-read today's catalog price.
        Optional<AppointmentView> existing = appointmentRepository.findById(event.appointmentId());
        BigDecimal currentPrice = existing.map(AppointmentView::getSnapshotPrice).orElse(medicalPackage.price());
        int currentPriceVersion = existing.map(AppointmentView::getSnapshotPriceVersion)
                .orElse(medicalPackage.priceVersion());

        AppointmentView view = AppointmentView.builder()
                .id(event.appointmentId())
                .patientId(event.patientId())
                // Events stored before they carried the patient keep what the view already has.
                .patientName(Optional.ofNullable(event.patientName())
                        .or(() -> existing.map(AppointmentView::getPatientName))
                        .orElse(null))
                .patientEmail(Optional.ofNullable(event.patientEmail())
                        .or(() -> existing.map(AppointmentView::getPatientEmail))
                        .orElse(null))
                .shift(slotView.getShift())
                .date(slotView.getDate())
                .medicalPackageId(medicalPackage.id())
                .snapshotPrice(currentPrice)
                .snapshotPriceVersion(currentPriceVersion)
                .state(AppointmentState.CREATED.name())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        appointmentRepository.save(view);

        log.debug("AppointmentView saved for appointmentId={}", event.appointmentId());
    }

    @EventHandler
    public void on(AppointmentPatientChangedEvent event) {
        appointmentRepository.findById(event.appointmentId())
                .ifPresent(view -> {
                    view.setPatientId(event.patientId());
                    view.markUpdated();
                    appointmentRepository.save(view);
                });
    }

    @EventHandler
    public void on(AppointmentStateUpdatedEvent event) {
        appointmentRepository.findById(event.appointmentId())
                .ifPresent(view -> {
                    view.setState(event.newState());
                    view.markUpdated();
                    appointmentRepository.save(view);
                });
    }

    @EventHandler
    public void on(AppointmentRemindedEvent event) {
        appointmentRepository.findById(event.appointmentId())
                .ifPresent(view -> {
                    view.setReminded(true);
                    view.markUpdated();
                    appointmentRepository.save(view);
                });
    }
}
