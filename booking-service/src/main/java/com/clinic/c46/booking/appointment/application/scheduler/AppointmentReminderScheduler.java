package com.clinic.c46.booking.appointment.application.scheduler;

import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Finds tomorrow's appointments and delegates the sending to {@link AppointmentReminderSender}.
 *
 * <p>Sending lives in a separate bean on purpose: a self-invocation would bypass the AOP proxy
 * and disable its {@code @Retryable}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentReminderScheduler {

    private final AppointmentViewRepository appointmentViewRepository;
    private final AppointmentReminderSender reminderSender;

    /**
     * Runs on a configurable cron (every 2 hours by default).
     * Finds tomorrow's not-yet-reminded appointments and emails them.
     */
    @Scheduled(cron = "${appointment.reminder.cron:0 0 * * * *}")
    public void sendAppointmentReminders() {
        log.info("Running appointment reminder scheduler");

        LocalDate reminderDate = LocalDate.now().plusDays(1);

        List<AppointmentView> appointments = appointmentViewRepository.findByDateAndStateAndIsRemindedFalse(
                reminderDate,
                AppointmentState.CREATED.name()
        );

        log.info("Found {} appointments scheduled for {} that need reminders",
                appointments.size(), reminderDate);

        for (AppointmentView appointment : appointments) {
            try {
                reminderSender.send(appointment.getId());
            } catch (Exception e) {
                // One failing appointment must not block the rest.
                log.error("Unexpected failure while reminding appointment {}", appointment.getId(), e);
            }
        }
    }
}
