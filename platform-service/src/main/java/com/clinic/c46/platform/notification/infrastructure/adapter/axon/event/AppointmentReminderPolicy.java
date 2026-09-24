package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.event.AppointmentRemindedEvent;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationDeduplicationGuard;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.exception.DataNotFoundRetryableException;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.template.EmailTemplate;
import com.clinic.c46.platform.notification.infrastructure.config.NotificationProcessingGroupConfig;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.EventMessage;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

/** Sends the appointment reminder email off {@link AppointmentRemindedEvent} instead of a cross-BC command. */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup(NotificationProcessingGroupConfig.PROCESSING_GROUP)
public class AppointmentReminderPolicy {

    private final AppointmentLookup appointmentLookup;
    private final EmailTemplateFactory emailTemplateFactory;
    private final EmailVariablesAssembler variablesAssembler;
    private final NotificationSenderService notificationSenderService;
    private final NotificationDeduplicationGuard dedupe;

    @EventHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}",
            backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void on(AppointmentRemindedEvent event, EventMessage<?> eventMessage) {
        AppointmentDetailsDto appointment = requireData(
                () -> appointmentLookup.findDetailsById(event.appointmentId()), "Appointment", event.appointmentId());

        try {
            dedupe.sendOnce(eventMessage.getIdentifier(), "appointment-reminder", eventMessage.getTimestamp(),
                    () -> {
                        String html = emailTemplateFactory.renderTemplate(EmailTemplate.APPOINTMENT_REMINDER,
                                variablesAssembler.appointmentReminder(appointment));
                        notificationSenderService.sendEmail(appointment.getPatientEmail(),
                                appointment.getPatientEmail(), EmailTemplate.APPOINTMENT_REMINDER.getSubject(), html);
                        log.info("[AppointmentReminderPolicy] Appointment reminder email sent to: {}",
                                appointment.getPatientEmail());
                    });
        } catch (Exception e) {
            // Permanent (template render / SMTP): retrying will not help.
            log.error("[AppointmentReminderPolicy] Failed to send reminder email for: {}", event.appointmentId(), e);
        }
    }

    private <T> T requireData(Supplier<Optional<T>> reader, String what, String id) {
        Optional<T> result;
        try {
            result = reader.get();
        } catch (Exception e) {
            log.warn("[AppointmentReminderPolicy] Lookup of {} {} failed, will retry: {}", what, id, e.toString());
            throw new DataNotFoundRetryableException(what + " query failed for: " + id, e);
        }
        return result.orElseThrow(() -> {
            log.warn("[AppointmentReminderPolicy] {} not found: {}, will retry", what, id);
            return new DataNotFoundRetryableException(what + " not found: " + id);
        });
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, AppointmentRemindedEvent event, EventMessage<?> eventMessage) {
        log.error("[AppointmentReminderPolicy] Failed to send reminder email after retries for "
                + "appointmentId: {}, reason: {}", event.appointmentId(), e.getMessage(), e);
    }
}
