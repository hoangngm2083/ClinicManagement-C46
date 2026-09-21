package com.clinic.c46.booking.appointment.application.scheduler;

import com.clinic.c46.booking.appointment.domain.command.MarkAppointmentAsRemindedCommand;
import com.clinic.c46.platform.contract.command.RemindAppointmentCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Sends one appointment reminder, with retry that actually works.
 *
 * <p>Must stay a separate bean: Spring Retry works through an AOP proxy, so calling this from
 * {@code AppointmentReminderScheduler} via {@code this.xxx()} would silently disable
 * {@code @Retryable} and {@code @Recover}.
 *
 * <p>Known gap: {@code isReminded} lives in the read model and is set only after a successful
 * send, so a lagging projection can cause a duplicate email on the next cron run.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentReminderSender {

    /** Max attempts when sending a reminder. */
    public static final int MAX_ATTEMPTS = 3;

    private final CommandGateway commandGateway;

    /**
     * Sends {@link RemindAppointmentCommand}, then marks the appointment as reminded.
     * Runs through the proxy, so transient failures are retried up to {@link #MAX_ATTEMPTS} times.
     */
    @Retryable(
            maxAttempts = MAX_ATTEMPTS,
            backoff = @Backoff(delay = 2000, multiplier = 2),
            retryFor = {Exception.class}
    )
    public void send(String appointmentId) {
        commandGateway.send(RemindAppointmentCommand.builder()
                        .notificationId(UUID.randomUUID().toString())
                        .appointmentId(appointmentId)
                        .build())
                .thenCompose(result -> {
                    log.info("Successfully sent reminder command for appointment: {}", appointmentId);
                    return commandGateway.send(MarkAppointmentAsRemindedCommand.builder()
                            .appointmentId(appointmentId)
                            .build());
                })
                .thenAccept(result -> log.info("Successfully marked appointment as reminded: {}", appointmentId))
                .join(); // block so the exception surfaces for @Retryable
    }

    /** Runs when attempts are exhausted; swallows so the scheduler keeps going through the list. */
    @Recover
    public void recoverFromSendFailure(Exception e, String appointmentId) {
        log.error("All retry attempts exhausted for appointment: {}. Manual intervention required.",
                appointmentId, e);
        // TODO: persist failed reminders to a dedicated table for manual retry
    }
}
