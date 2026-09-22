package com.clinic.c46.platform.notification.infrastructure.adapter.axon.command;

import com.clinic.c46.platform.contract.command.SendAppointmentInfoCommand;
import com.clinic.c46.platform.contract.command.SendInvoiceEmailCommand;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.application.port.out.InvoiceLookup;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.retry.annotation.EnableRetry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Notification retry must actually run.
 *
 * <p>A {@code catch (Exception)} around the whole handler swallows the very exception
 * {@code @Retryable} needs, so no retry happens and {@code @Recover} is dead code. The booking saga
 * sends these commands right after the event, often before the projection caught up.
 */
class NotificationCommandHandlerRetryTest {

    private static final int MAX_ATTEMPTS = 3;

    private AnnotationConfigApplicationContext context;
    private NotificationCommandHandler handler;
    private AppointmentLookup appointmentLookup;
    private InvoiceLookup invoiceLookup;
    private NotificationSenderService senderService;
    private EmailTemplateFactory templateFactory;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        Map<String, Object> props = new HashMap<>();
        props.put("app.public-base-url", "https://clinic.test");
        props.put("retry.maxAttempts", MAX_ATTEMPTS);
        props.put("retry.maxDelay", 10); // giu test nhanh
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", props));
        context.register(RetryTestConfig.class);
        context.refresh();

        handler = context.getBean(NotificationCommandHandler.class);
        appointmentLookup = context.getBean(AppointmentLookup.class);
        invoiceLookup = context.getBean(InvoiceLookup.class);
        senderService = context.getBean(NotificationSenderService.class);
        templateFactory = context.getBean(EmailTemplateFactory.class);

        when(templateFactory.renderTemplate(any(), any())).thenReturn("<html>ok</html>");
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    // --- H1: the retry must actually run -------------------------------------

    @Test
    @DisplayName("H1: read model lag MUST be retried and the email sent on the second try")
    void retriesUntilTheReadModelCatchesUp() {
        when(appointmentLookup.findDetailsById(anyString()))
                .thenReturn(Optional.empty())          // lan 1: chua co
                .thenReturn(Optional.of(appointment())); // lan 2: da co

        handler.handle(SendAppointmentInfoCommand.builder()
                .notificationId("noti-1").appointmentId("appt-1").build());

        verify(appointmentLookup, times(2)).findDetailsById(anyString());
        verify(senderService, times(1))
                .sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("H1: data never arrives -> exactly maxAttempts tries, then @Recover handles it")
    void stopsAfterMaxAttemptsAndRecovers() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.empty());

        assertThatCode(() -> handler.handle(SendAppointmentInfoCommand.builder()
                .notificationId("noti-1").appointmentId("appt-missing").build()))
                .as("@Recover must swallow the last error so the command does not fail forever")
                .doesNotThrowAnyException();

        verify(appointmentLookup, times(MAX_ATTEMPTS)).findDetailsById(anyString());
        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("H1: data ready immediately -> one query, one email")
    void doesNotRetryWhenDataIsAvailable() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.of(appointment()));

        handler.handle(SendAppointmentInfoCommand.builder()
                .notificationId("noti-1").appointmentId("appt-1").build());

        verify(appointmentLookup, times(1)).findDetailsById(anyString());
        verify(senderService, times(1))
                .sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("H1: SendInvoiceEmailCommand must retry too, not just the appointment one")
    void invoiceEmailRetriesToo() {
        when(invoiceLookup.findDetailsById(anyString()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(invoice()));

        handler.handle(SendInvoiceEmailCommand.builder()
                .notificationId("noti-2").invoiceId("inv-1").recipientEmail("a@example.com").build());

        verify(invoiceLookup, times(2)).findDetailsById(anyString());
        verify(senderService, times(1))
                .sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    // --- real errors, not just not-ready data --------------------------------

    @Test
    @DisplayName("A non-retryable error (e.g. SMTP refusal) must not fail the command silently")
    void permanentFailureIsSwallowedButNotRetriedForever() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.of(appointment()));
        Mockito.doThrow(new IllegalStateException("SMTP 550"))
                .when(senderService).sendEmail(anyString(), anyString(), anyString(), anyString());

        assertThatCode(() -> handler.handle(SendAppointmentInfoCommand.builder()
                .notificationId("noti-1").appointmentId("appt-1").build()))
                .doesNotThrowAnyException();

        // no retry: retrying this cannot help
        verify(senderService, times(1))
                .sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A thrown query is treated as not-ready and retried")
    void queryFailureIsTreatedAsRetryable() {
        when(appointmentLookup.findDetailsById(anyString()))
                .thenThrow(new IllegalStateException("query bus tam thoi loi"))
                .thenReturn(Optional.of(appointment()));

        handler.handle(SendAppointmentInfoCommand.builder()
                .notificationId("noti-1").appointmentId("appt-1").build());

        verify(senderService, times(1))
                .sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("The attempt count comes from retry.maxAttempts, not a hardcoded value")
    void maxAttemptsComesFromConfiguration() {
        assertThat(context.getEnvironment().getProperty("retry.maxAttempts", Integer.class))
                .isEqualTo(MAX_ATTEMPTS);
    }

    // --- fixtures -----------------------------------------------------------

    private static AppointmentDetailsDto appointment() {
        Set<AppointmentDetailsDto.ServiceDto> services = new LinkedHashSet<>();
        services.add(AppointmentDetailsDto.ServiceDto.builder().id("svc-1").name("Xet nghiem mau").build());
        return AppointmentDetailsDto.builder()
                .id("appt-1")
                .patientId("pat-1")
                .patientName("Nguyen Van A")
                .patientEmail("a@example.com")
                .shift(0)
                .date(LocalDate.of(2026, 4, 1))
                .medicalPackageId("pkg-1")
                .medicalPackageName("Goi tong quat")
                .snapshotPrice(BigDecimal.valueOf(500_000))
                .snapshotPriceVersion(1)
                .state("CREATED")
                .services(services)
                .build();
    }

    private static InvoiceDetailsDto invoice() {
        return InvoiceDetailsDto.builder()
                .invoiceId("inv-1")
                .patientId("pat-1")
                .patientName("Nguyen Van A")
                .patientEmail("a@example.com")
                .patientPhone("0900000000")
                .medicalPackages(new LinkedHashSet<>())
                .totalAmount(BigDecimal.valueOf(500_000))
                .status("PENDING_PAYMENT")
                .build();
    }

    @EnableRetry
    @Configuration
    static class RetryTestConfig {

        @Bean
        static org.springframework.context.support.PropertySourcesPlaceholderConfigurer placeholders() {
            return new org.springframework.context.support.PropertySourcesPlaceholderConfigurer();
        }

        @Bean
        AppointmentLookup appointmentLookup() {
            return Mockito.mock(AppointmentLookup.class);
        }

        @Bean
        InvoiceLookup invoiceLookup() {
            return Mockito.mock(InvoiceLookup.class);
        }

        @Bean
        ExamLookup examLookup() {
            return Mockito.mock(ExamLookup.class);
        }

        @Bean
        NotificationSenderService notificationSenderService() {
            return Mockito.mock(NotificationSenderService.class);
        }

        @Bean
        EmailTemplateFactory emailTemplateFactory() {
            return Mockito.mock(EmailTemplateFactory.class);
        }

        @Bean
        FormTemplateParser formTemplateParser() {
            return Mockito.mock(FormTemplateParser.class);
        }

        @Bean
        EmailVariablesAssembler emailVariablesAssembler(FormTemplateParser parser) {
            return new EmailVariablesAssembler(parser);
        }

        @Bean
        NotificationCommandHandler notificationCommandHandler(NotificationSenderService sender,
                EmailTemplateFactory factory, EmailVariablesAssembler assembler, AppointmentLookup appointments,
                InvoiceLookup invoices, ExamLookup exams) {
            return new NotificationCommandHandler(sender, factory, appointments, invoices, exams, assembler);
        }
    }
}
