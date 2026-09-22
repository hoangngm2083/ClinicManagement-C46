package com.clinic.c46.booking.appointment.application.scheduler;

import com.clinic.c46.booking.appointment.application.port.out.MedicalPackageRepViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.MedicalPackageRepView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Pre-creates examination slots for the coming weeks.
 *
 * <p>Slot creation lives in {@link SlotCreator} on purpose: calling it in-class would bypass the
 * AOP proxy and disable its {@code @Retryable}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CreateSlotScheduler {

    private final SlotViewRepository slotViewRepository;
    private final MedicalPackageRepViewRepository medicalPackageViewRepository;
    private final SlotCreator slotCreator;

    @Value("${slot.creation.weeks-ahead:4}")
    private int weeksAhead;

    /** Runs once on startup: create slots for the next X weeks. */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        log.info("Application ready - initializing slots for the next {} weeks", weeksAhead);
        createSlotsForInitialPeriod();
    }

    /** Runs daily: create slots for the day exactly X weeks out. */
    @Scheduled(cron = "${slot.creation.cron:0 0 0 * * *}")
    public void createDailySlots() {
        log.info("Running daily slot creation scheduler");
        LocalDate targetDate = LocalDate.now().plusWeeks(weeksAhead);
        log.info("Creating slots for date: {}", targetDate);
        createSlotsForDate(targetDate);
    }

    /** Creates slots for the whole window from today to X weeks out. */
    public void createSlotsForInitialPeriod() {
        LocalDate startDate = LocalDate.now();
        LocalDate endDate = startDate.plusWeeks(weeksAhead);

        log.info("Creating initial slots from {} to {}", startDate, endDate);

        int totalSlotsCreated = 0;
        for (LocalDate date = startDate; date.isBefore(endDate); date = date.plusDays(1)) {
            totalSlotsCreated += createSlotsForDate(date);
        }

        log.info("Initial slot creation completed. Total slots created: {}", totalSlotsCreated);
    }

    /**
     * Creates both shifts (0 = morning, 1 = afternoon) for every package without a slot that day.
     *
     * @return number of slots created
     */
    public int createSlotsForDate(LocalDate date) {
        List<MedicalPackageRepView> medicalPackages = medicalPackageViewRepository.findAll();

        if (medicalPackages.isEmpty()) {
            log.warn("No medical packages found. Skipping slot creation for date: {}", date);
            return 0;
        }

        int slotsCreated = 0;

        for (MedicalPackageRepView medicalPackage : medicalPackages) {
            for (int shift = 0; shift <= 1; shift++) {
                if (slotViewRepository.existsByDateAndShiftAndMedicalPackageId(
                        date, shift, medicalPackage.getMedicalPackageId())) {
                    log.debug("Slot already exists for date: {}, shift: {}, package: {}. Skipping.",
                            date, shift, medicalPackage.getMedicalPackageName());
                    continue;
                }

                try {
                    // Separate bean -> goes through the AOP proxy -> @Retryable actually runs.
                    slotCreator.createSlot(date, shift, medicalPackage.getMedicalPackageId());
                    slotsCreated++;
                    log.debug("Created slot for date: {}, shift: {}, package: {}",
                            date, shift, medicalPackage.getMedicalPackageName());
                } catch (Exception e) {
                    log.error("Failed to create slot for date: {}, shift: {}, package: {}",
                            date, shift, medicalPackage.getMedicalPackageName(), e);
                }
            }
        }

        log.info("Created {} slots for date: {}", slotsCreated, date);
        return slotsCreated;
    }
}
