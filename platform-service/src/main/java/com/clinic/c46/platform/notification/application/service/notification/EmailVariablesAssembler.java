package com.clinic.c46.platform.notification.application.service.notification;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.application.service.notification.dto.AppointmentReminderTemplateVariables;
import com.clinic.c46.platform.notification.application.service.notification.dto.AppointmentTemplateVariables;
import com.clinic.c46.platform.notification.application.service.notification.dto.EmailVerificationTemplateVariables;
import com.clinic.c46.platform.notification.application.service.notification.dto.ExamResultTemplateVariables;
import com.clinic.c46.platform.notification.application.service.notification.dto.InvoiceTemplateVariables;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Turns a context's contract DTO into the variables an email template renders. This is the "what goes in the
 * email" decision; rendering the HTML and sending it stay in the infrastructure handler.
 */
@Component
@RequiredArgsConstructor
public class EmailVariablesAssembler {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final FormTemplateParser formTemplateParser;

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    public EmailVerificationTemplateVariables emailVerification(String callbackUrl) {
        return EmailVerificationTemplateVariables.builder().callbackUrl(callbackUrl).build();
    }

    public InvoiceTemplateVariables invoiceReceipt(InvoiceDetailsDto invoice) {
        List<InvoiceTemplateVariables.InvoiceItem> items = invoice.medicalPackages().stream()
                .map(pkg -> InvoiceTemplateVariables.InvoiceItem.builder()
                        .name(pkg.name())
                        .price(formatCurrency(pkg.price()))
                        .build())
                .collect(Collectors.toList());

        return InvoiceTemplateVariables.builder()
                .patientName(invoice.patientName())
                .invoiceId(invoice.invoiceId())
                .paymentDate(LocalDateTime.now().format(DATE_TIME))
                .totalAmount(formatCurrency(invoice.totalAmount()))
                .items(items)
                .build();
    }

    public ExamResultTemplateVariables examResult(ExamDetailsDto exam) {
        List<ExamResultTemplateVariables.ResultItem> resultItems = exam.results().stream()
                .map(result -> ExamResultTemplateVariables.ResultItem.builder()
                        .serviceName(result.serviceName())
                        .doctorName(result.doctorName())
                        .resultHtmlContent(formTemplateParser.parse(result.serviceFormTemplate(), result.data()))
                        .build())
                .collect(Collectors.toList());

        return ExamResultTemplateVariables.builder()
                .patientName(exam.patientName())
                .examinationId(exam.id())
                .completionDate(LocalDateTime.now().format(DATE_TIME))
                .resultItems(resultItems)
                .build();
    }

    public AppointmentTemplateVariables appointmentConfirmation(AppointmentDetailsDto appointment) {
        List<AppointmentTemplateVariables.ServiceItem> serviceItems = appointment.getServices().stream()
                .map(service -> AppointmentTemplateVariables.ServiceItem.builder().name(service.getName()).build())
                .collect(Collectors.toList());

        return AppointmentTemplateVariables.builder()
                .patientName(appointment.getPatientName())
                .appointmentId(appointment.getId())
                .appointmentDate(appointment.getDate().format(DATE))
                .shift(appointment.getShift())
                .appointmentState(appointment.getState())
                .medicalPackageName(appointment.getMedicalPackageName())
                .services(serviceItems)
                .publicBaseUrl(publicBaseUrl)
                .build();
    }

    public AppointmentReminderTemplateVariables appointmentReminder(AppointmentDetailsDto appointment) {
        return AppointmentReminderTemplateVariables.builder()
                .patientName(appointment.getPatientName())
                .appointmentDate(appointment.getDate().format(DATE))
                .shift(appointment.getShift())
                .medicalPackageName(appointment.getMedicalPackageName())
                .build();
    }

    private static String formatCurrency(java.math.BigDecimal amount) {
        return String.format("%,.0f VNĐ", amount);
    }
}
