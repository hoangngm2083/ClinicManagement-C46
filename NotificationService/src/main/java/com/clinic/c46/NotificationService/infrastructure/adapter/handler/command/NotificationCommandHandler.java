package com.clinic.c46.NotificationService.infrastructure.adapter.handler.command;

import com.clinic.c46.CommonService.command.notification.*;
import com.clinic.c46.CommonService.dto.AppointmentDetailsDto;
import com.clinic.c46.CommonService.dto.ExamDetailsDto;
import com.clinic.c46.CommonService.dto.InvoiceDetailsDto;
import com.clinic.c46.CommonService.query.appointment.GetAppointmentDetailsByIdQuery;
import com.clinic.c46.CommonService.query.examination.GetExamDetailsByIdQuery;
import com.clinic.c46.CommonService.query.invoice.GetInvoiceDetailsByIdQuery;
import com.clinic.c46.NotificationService.application.service.notification.NotificationSenderService;
import com.clinic.c46.NotificationService.infrastructure.adapter.exception.DataNotFoundRetryableException;
import com.clinic.c46.NotificationService.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import com.clinic.c46.NotificationService.infrastructure.adapter.strategy.email.parser.FormTemplateParser;
import com.clinic.c46.NotificationService.infrastructure.adapter.strategy.email.template.EmailTemplate;
import com.clinic.c46.NotificationService.infrastructure.adapter.strategy.email.template.variables.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Sends notification emails, driven by commands.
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
    private final QueryGateway queryGateway;
    private final FormTemplateParser formTemplateParser;

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @CommandHandler
    public void handle(SendOTPVerificationCommand command) {
        EmailVerificationTemplateVariables vars = EmailVerificationTemplateVariables.builder()
                .callbackUrl(command.callbackUrl())
                .build();
        String html = emailTemplateFactory.renderTemplate(EmailTemplate.EMAIL_VERIFICATION, vars);
        notificationSenderService.sendEmail(command.to(), command.to(),
                EmailTemplate.EMAIL_VERIFICATION.getSubject(), html);
    }

    @CommandHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}", backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public void handle(SendInvoiceEmailCommand command) {
        log.info("[NotificationCommandHandler] Handling SendInvoiceEmailCommand for invoice: {}", command.invoiceId());

        InvoiceDetailsDto invoice = requireData(
                () -> queryGateway.query(new GetInvoiceDetailsByIdQuery(command.invoiceId()),
                        ResponseTypes.optionalInstanceOf(InvoiceDetailsDto.class)).join(),
                "Invoice", command.invoiceId());

        try {
            List<InvoiceTemplateVariables.InvoiceItem> items = invoice.medicalPackages()
                    .stream()
                    .map(pkg -> InvoiceTemplateVariables.InvoiceItem.builder()
                            .name(pkg.name())
                            .price(String.format("%,.0f VNĐ", pkg.price()))
                            .build())
                    .collect(Collectors.toList());

            InvoiceTemplateVariables variables = InvoiceTemplateVariables.builder()
                    .patientName(invoice.patientName())
                    .invoiceId(invoice.invoiceId())
                    .paymentDate(LocalDateTime.now()
                            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                    .totalAmount(String.format("%,.0f VNĐ", invoice.totalAmount()))
                    .items(items)
                    .build();

            String htmlContent = emailTemplateFactory.renderTemplate(EmailTemplate.INVOICE_RECEIPT, variables);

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

        ExamDetailsDto exam = requireData(
                () -> queryGateway.query(new GetExamDetailsByIdQuery(command.examinationId()),
                        ResponseTypes.optionalInstanceOf(ExamDetailsDto.class)).join(),
                "Exam", command.examinationId());

        try {
            List<ExamResultTemplateVariables.ResultItem> resultItems = exam.results()
                    .stream()
                    .map(result -> ExamResultTemplateVariables.ResultItem.builder()
                            .serviceName(result.serviceName())
                            .doctorName(result.doctorName())
                            .resultHtmlContent(formTemplateParser.parse(result.serviceFormTemplate(), result.data()))
                            .build())
                    .collect(Collectors.toList());

            ExamResultTemplateVariables variables = ExamResultTemplateVariables.builder()
                    .patientName(exam.patientName())
                    .examinationId(exam.id())
                    .completionDate(LocalDateTime.now()
                            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                    .resultItems(resultItems)
                    .build();

            String htmlContent = emailTemplateFactory.renderTemplate(EmailTemplate.EXAM_RESULT, variables);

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
                () -> queryGateway.query(new GetAppointmentDetailsByIdQuery(command.appointmentId()),
                        ResponseTypes.optionalInstanceOf(AppointmentDetailsDto.class)).join(),
                "Appointment", command.appointmentId());

        try {
            List<AppointmentTemplateVariables.ServiceItem> serviceItems = appointmentDetails.getServices()
                    .stream()
                    .map(service -> AppointmentTemplateVariables.ServiceItem.builder()
                            .name(service.getName())
                            .build())
                    .collect(Collectors.toList());

            AppointmentTemplateVariables variables = AppointmentTemplateVariables.builder()
                    .patientName(appointmentDetails.getPatientName())
                    .appointmentId(appointmentDetails.getId())
                    .appointmentDate(appointmentDetails.getDate()
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    .shift(appointmentDetails.getShift())
                    .appointmentState(appointmentDetails.getState())
                    .medicalPackageName(appointmentDetails.getMedicalPackageName())
                    .services(serviceItems)
                    .publicBaseUrl(publicBaseUrl)
                    .build();

            String htmlContent = emailTemplateFactory.renderTemplate(
                    EmailTemplate.APPOINTMENT_CONFIRMATION, variables);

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
                () -> queryGateway.query(new GetAppointmentDetailsByIdQuery(command.appointmentId()),
                        ResponseTypes.optionalInstanceOf(AppointmentDetailsDto.class)).join(),
                "Appointment", command.appointmentId());

        try {
            AppointmentReminderTemplateVariables variables = AppointmentReminderTemplateVariables.builder()
                    .patientName(reminderAppointment.getPatientName())
                    .appointmentDate(reminderAppointment.getDate()
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    .shift(reminderAppointment.getShift())
                    .medicalPackageName(reminderAppointment.getMedicalPackageName())
                    .build();

            String htmlContent = emailTemplateFactory.renderTemplate(
                    EmailTemplate.APPOINTMENT_REMINDER, variables);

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
     * the query bus fails, throws {@link DataNotFoundRetryableException} OUT of the method so
     * {@code @Retryable} can retry.
     */
    private <T> T requireData(java.util.function.Supplier<Optional<T>> reader, String what, String id) {
        Optional<T> result;
        try {
            result = reader.get();
        } catch (Exception e) {
            log.warn("[NotificationCommandHandler] Query {} {} failed, will retry: {}", what, id, e.toString());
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
