package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.clinical.contract.patient.PatientIdentityKey;
import com.clinic.c46.booking.appointment.application.port.in.PendingPatients;
import com.clinic.c46.booking.appointment.application.port.out.PatientDirectory;
import com.clinic.c46.booking.appointment.application.port.out.TempPatientRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.TempPatient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PendingPatientService implements PendingPatients {

    private static final Duration ABANDONED_AFTER = Duration.ofDays(1);

    private final TempPatientRepository tempPatients;
    private final PatientDirectory patientDirectory;

    @Override
    public String resolve(String bookingId, String name, String phone, String candidateId) {
        Optional<String> key = PatientIdentityKey.of(name, phone);
        if (key.isEmpty()) {
            return candidateId;
        }
        Optional<TempPatient> pending = tempPatients.findFirstByIdentityKey(key.get());
        if (pending.isEmpty()) {
            Optional<String> known = findKnown(name, phone);
            if (known.isPresent()) {
                return known.get();
            }
        }
        // A row per booking, so that one failing booking does not take the id away from another.
        String patientId = pending.map(TempPatient::getPatientId)
                .orElse(candidateId);
        tempPatients.save(new TempPatient(bookingId, key.get(), patientId, LocalDateTime.now()));
        return patientId;
    }

    @Override
    public void discard(String bookingId) {
        tempPatients.deleteById(bookingId);
    }

    /** A booking does not wait for clinical: it matches the person again when it takes the booking over. */
    private Optional<String> findKnown(String name, String phone) {
        try {
            return patientDirectory.findIdByIdentity(name, phone);
        } catch (Exception e) {
            log.warn("[PendingPatientService] Cannot ask clinical, booking under a temporary id", e);
            return Optional.empty();
        }
    }

    /** Rows of bookings that never reported an end. */
    @Scheduled(cron = "${appointment.temp-patient.purge-cron:0 30 3 * * *}")
    public void purgeAbandoned() {
        int removed = tempPatients.deleteOlderThan(LocalDateTime.now()
                .minus(ABANDONED_AFTER));
        if (removed > 0) {
            log.info("[PendingPatientService] Removed {} abandoned temporary patients", removed);
        }
    }
}
