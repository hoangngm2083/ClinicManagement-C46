package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;


import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.domain.event.AppointmentDeletedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentStateUpdatedEvent;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import com.clinic.c46.booking.appointment.infrastructure.adapter.exception.DataNotFoundRetryableException;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import com.clinic.c46.booking.contract.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.contract.event.AppointmentRemindedEvent;
import com.clinic.c46.booking.contract.event.PatientCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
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
    private final PatientReadService patientReadService;

    @EventHandler
    public void on(AppointmentDeletedEvent event) {
        appointmentRepository.deleteById(event.appointmentId());
    }

    @EventHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttempts = 5,
               backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 10000))
    public void on(AppointmentCreatedEvent event) {

        log.debug("Processing AppointmentCreatedEvent: {}", event);

        SlotView slotView = slotViewRepository.findById(event.slotId())
                .orElseThrow(() -> new IllegalStateException("Slot not found yet for event: " + event.slotId()));

        PackageSummary medicalPackage = packageLookup.find(slotView.getMedicalPackageId())
                .orElseThrow(() -> new IllegalStateException(
                        "MedicalPackage not available yet for slot: " + slotView.getMedicalPackageId()));

        // Fetch patient with retry mechanism
        PatientInfo patient = fetchPatientWithRetry(event.patientId());

        // Keep the price taken the first time: a replay must not re-read today's catalog price.
        Optional<AppointmentView> existing = appointmentRepository.findById(event.appointmentId());
        BigDecimal currentPrice = existing.map(AppointmentView::getSnapshotPrice).orElse(medicalPackage.price());
        int currentPriceVersion = existing.map(AppointmentView::getSnapshotPriceVersion)
                .orElse(medicalPackage.priceVersion());

        AppointmentView view = AppointmentView.builder()
                .id(event.appointmentId())
                .patientId(event.patientId())
                .patientName(patient.name())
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

    /** The patient projection is written by another processor, so it can still be behind this event. */
    private PatientInfo fetchPatientWithRetry(String patientId) {
        return patientReadService.findById(patientId)
                .orElseThrow(() -> {
                    log.warn("Patient not found: {}, will retry", patientId);
                    return new DataNotFoundRetryableException("Patient not found: " + patientId);
                });
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, AppointmentCreatedEvent event) {
        log.error("Failed to process AppointmentCreatedEvent after retries. Patient not available: {}. " +
                  "Appointment will be created without patient details.", event.patientId(), e);

        // Create appointment view without patient details - will be updated later when patient becomes available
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
                .patientName("Patient details pending") // Temporary placeholder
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

        log.warn("AppointmentView saved with placeholder patient details for appointmentId={}. " +
                "Will need to be updated when patient becomes available.", event.appointmentId());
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

    @EventHandler
    public void on(PatientCreatedEvent event) {
        log.debug("Processing PatientCreatedEvent: {}", event.patientId());

        // Update any appointments that were created with placeholder patient names
        var appointmentsWithPlaceholder = appointmentRepository
                .findAllByPatientIdAndPatientName(event.patientId(), "Patient details pending");

        if (!appointmentsWithPlaceholder.isEmpty()) {
            log.info("Updating {} appointments for patient {} with real patient name: {}",
                    appointmentsWithPlaceholder.size(), event.patientId(), event.name());

            appointmentsWithPlaceholder.forEach(appointment -> {
                appointment.setPatientName(event.name());
                appointment.markUpdated();
                appointmentRepository.save(appointment);
            });

            log.debug("Successfully updated appointments for patient: {}", event.patientId());
        }
    }
}
