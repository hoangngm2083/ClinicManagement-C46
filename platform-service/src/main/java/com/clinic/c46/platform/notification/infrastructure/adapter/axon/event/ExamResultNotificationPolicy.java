package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.event.ExaminationCompletedEvent;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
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

/** Sends the exam result email off {@link ExaminationCompletedEvent} instead of a cross-BC command. */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup(NotificationProcessingGroupConfig.PROCESSING_GROUP)
public class ExamResultNotificationPolicy {

    private final ExamLookup examLookup;
    private final EmailTemplateFactory emailTemplateFactory;
    private final EmailVariablesAssembler variablesAssembler;
    private final NotificationSenderService notificationSenderService;
    private final NotificationDeduplicationGuard dedupe;

    @EventHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}",
            backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void on(ExaminationCompletedEvent event, EventMessage<?> eventMessage) {
        ExamDetailsDto exam = requireData(
                () -> examLookup.findDetailsById(event.examinationId()), "Exam", event.examinationId());

        try {
            dedupe.sendOnce(eventMessage.getIdentifier(), "exam-result", eventMessage.getTimestamp(),
                    () -> {
                        String html = emailTemplateFactory.renderTemplate(EmailTemplate.EXAM_RESULT,
                                variablesAssembler.examResult(exam));
                        notificationSenderService.sendEmail(exam.patientEmail(), exam.patientEmail(),
                                EmailTemplate.EXAM_RESULT.getSubject(), html);
                        log.info("[ExamResultNotificationPolicy] Exam result email sent to: {}", exam.patientEmail());
                    });
        } catch (Exception e) {
            // Permanent (template render / SMTP): retrying will not help.
            log.error("[ExamResultNotificationPolicy] Failed to send exam result email for: {}",
                    event.examinationId(), e);
        }
    }

    private <T> T requireData(Supplier<Optional<T>> reader, String what, String id) {
        Optional<T> result;
        try {
            result = reader.get();
        } catch (Exception e) {
            log.warn("[ExamResultNotificationPolicy] Lookup of {} {} failed, will retry: {}", what, id, e.toString());
            throw new DataNotFoundRetryableException(what + " query failed for: " + id, e);
        }
        return result.orElseThrow(() -> {
            log.warn("[ExamResultNotificationPolicy] {} not found: {}, will retry", what, id);
            return new DataNotFoundRetryableException(what + " not found: " + id);
        });
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, ExaminationCompletedEvent event, EventMessage<?> eventMessage) {
        log.error("[ExamResultNotificationPolicy] Failed to send exam result email after retries for "
                + "examinationId: {}, reason: {}", event.examinationId(), e.getMessage(), e);
    }
}
