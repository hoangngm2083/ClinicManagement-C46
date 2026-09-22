package com.clinic.c46.platform.notification.infrastructure.adapter.axon.command;

import com.clinic.c46.platform.contract.command.*;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
import com.clinic.c46.platform.notification.application.port.out.InvoiceLookup;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.exception.DataNotFoundRetryableException;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.template.EmailTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Sends notification emails, driven by commands: load the data, assemble it into template variables (application
 * concern, see {@link EmailVariablesAssembler}), render and send (adapter concerns).
 *
 * <p>Error policy - never wrap the whole body in {@code catch (Exception)}: that swallows the
 * {@link DataNotFoundRetryableException} that {@code @Retryable} needs to see, silently disabling
 * every retry and making {@code @Recover} dead code.
 * <ul>
 *   <li><b>Data not ready</b> (read model lag, query bus hiccup) -> rethrow so Spring Retry runs.
 *       This happens routinely: the booking saga sends the command right after
 *       {@code AppointmentCreatedEvent}, often before the projection caught up.</li>
 *   <li><b>Permanent</b> (broken template, SMTP refusal) -> log and stop; retrying will not help.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationCommandHandler {

    private final NotificationSenderService notificationSenderService;
    private final EmailTemplateFactory emailTemplateFactory;
    private final AppointmentLookup appointmentLookup;
    private final InvoiceLookup invoiceLookup;
    private final ExamLookup examLookup;
    private final EmailVariablesAssembler variablesAssembler;

    @CommandHandler
    public void handle(SendOTPVerificationCommand command) {
        String html = emailTemplateFactory.renderTemplate(EmailTemplate.EMAIL_VERIFICATION,
                variablesAssembler.emailVerification(command.callbackUrl()));
        notificationSenderService.sendEmail(command.to(), command.to(),
                EmailTemplate.EMAIL_VERIFICATION.getSubject(), html);
    }

    @CommandHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}", backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void handle(SendInvoiceEmailCommand command) {
        log.info("[NotificationCommandHandler] Handling SendInvoiceEmailCommand for invoice: {}", command.invoiceId());

        InvoiceDetailsDto invoice = requireData(() -> invoiceLookup.findDetailsById(command.invoiceId()),
                "Invoice", command.invoiceId());

        try {
            String htmlContent = emailTemplateFactory.renderTemplate(EmailTemplate.INVOICE_RECEIPT,
                    variablesAssembler.invoiceReceipt(invoice));

            notificationSenderService.sendEmail(command.recipientEmail(), command.recipientEmail(),
                    EmailTemplate.INVOICE_RECEIPT.getSubject(), htmlContent);

            log.info("[NotificationCommandHandler] Invoice email sent successfully to: {}", command.recipientEmail());

        } catch (Exception e) {
            // Permanent (template render / SMTP): retrying will not help.
            log.error("[NotificationCommandHandler] Failed to send invoice email for: {}", command.invoiceId(), e);
        }
    }

    @CommandHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}", backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void handle(SendExamResultEmailCommand command) {

        ExamDetailsDto exam = requireData(() -> examLookup.findDetailsById(command.examinationId()),
                "Exam", command.examinationId());

        try {
            String htmlContent = emailTemplateFactory.renderTemplate(EmailTemplate.EXAM_RESULT,
                    variablesAssembler.examResult(exam));

            notificationSenderService.sendEmail(exam.patientEmail(), exam.patientEmail(),
                    EmailTemplate.EXAM_RESULT.getSubject(), htmlContent);

            log.info("[NotificationCommandHandler] Exam result email sent successfully to: {}", exam.patientEmail());

        } catch (Exception e) {
            log.error("[NotificationCommandHandler] Failed to send exam result email for: {}",
                    command.examinationId(), e);
        }
    }

    @CommandHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}", backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void handle(SendAppointmentInfoCommand command) {
        log.info("[NotificationCommandHandler] Handling SendAppointmentInfoCommand for appointment: {}",
                command.appointmentId());

        AppointmentDetailsDto appointmentDetails = requireData(
                () -> appointmentLookup.findDetailsById(command.appointmentId()), "Appointment",
                command.appointmentId());

        try {
            String htmlContent = emailTemplateFactory.renderTemplate(EmailTemplate.APPOINTMENT_CONFIRMATION,
                    variablesAssembler.appointmentConfirmation(appointmentDetails));

            notificationSenderService.sendEmail(appointmentDetails.getPatientEmail(),
                    appointmentDetails.getPatientEmail(),
                    EmailTemplate.APPOINTMENT_CONFIRMATION.getSubject(), htmlContent);

            log.info("[NotificationCommandHandler] Appointment email sent successfully to: {}",
                    appointmentDetails.getPatientEmail());

        } catch (Exception e) {
            log.error("[NotificationCommandHandler] Failed to send appointment email for: {}",
                    command.appointmentId(), e);
        }
    }

    @CommandHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}", backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void handle(RemindAppointmentCommand command) {
        log.info("[NotificationCommandHandler] Handling RemindAppointmentCommand for appointment: {}",
                command.appointmentId());

        AppointmentDetailsDto reminderAppointment = requireData(
                () -> appointmentLookup.findDetailsById(command.appointmentId()), "Appointment",
                command.appointmentId());

        try {
            String htmlContent = emailTemplateFactory.renderTemplate(EmailTemplate.APPOINTMENT_REMINDER,
                    variablesAssembler.appointmentReminder(reminderAppointment));

            notificationSenderService.sendEmail(reminderAppointment.getPatientEmail(),
                    reminderAppointment.getPatientEmail(),
                    EmailTemplate.APPOINTMENT_REMINDER.getSubject(), htmlContent);

            log.info("[NotificationCommandHandler] Appointment reminder email sent successfully to: {}",
                    reminderAppointment.getPatientEmail());

        } catch (Exception e) {
            log.error("[NotificationCommandHandler] Failed to send appointment reminder email for: {}",
                    command.appointmentId(), e);
        }
    }

    /**
     * Loads the data the email needs. When the read model has not caught up (empty Optional) or
     * the lookup fails, throws {@link DataNotFoundRetryableException} OUT of the method so
     * {@code @Retryable} can retry.
     */
    private <T> T requireData(java.util.function.Supplier<Optional<T>> reader, String what, String id) {
        Optional<T> result;
        try {
            result = reader.get();
        } catch (Exception e) {
            log.warn("[NotificationCommandHandler] Lookup of {} {} failed, will retry: {}", what, id, e.toString());
            throw new DataNotFoundRetryableException(what + " query failed for: " + id, e);
        }
        return result.orElseThrow(() -> {
            log.warn("[NotificationCommandHandler] {} not found: {}, will retry", what, id);
            return new DataNotFoundRetryableException(what + " not found: " + id);
        });
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, SendInvoiceEmailCommand command) {
        log.error("[NotificationCommandHandler] Failed to send invoice email after retries for invoiceId: {}, reason: {}",
                command.invoiceId(), e.getMessage(), e);
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, SendExamResultEmailCommand command) {
        log.error("[NotificationCommandHandler] Failed to send exam result email after retries for examinationId: {}, reason: {}",
                command.examinationId(), e.getMessage(), e);
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, SendAppointmentInfoCommand command) {
        log.error("[NotificationCommandHandler] Failed to send appointment info email after retries for appointmentId: {}, reason: {}",
                command.appointmentId(), e.getMessage(), e);
    }

    @Recover
    public void recover(DataNotFoundRetryableException e, RemindAppointmentCommand command) {
        log.error("[NotificationCommandHandler] Failed to send appointment reminder email after retries for appointmentId: {}, reason: {}",
                command.appointmentId(), e.getMessage(), e);
    }
}
