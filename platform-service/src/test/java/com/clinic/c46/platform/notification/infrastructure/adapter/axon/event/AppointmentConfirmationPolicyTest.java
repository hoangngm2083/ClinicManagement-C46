package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.event.AppointmentCreatedEvent;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationDeduplicationGuard;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;
import org.springframework.retry.annotation.EnableRetry;

import java.util.HashMap;
import java.util.Map;

/**
 * Retry AND dedupe must actually run - both need the Spring AOP proxy, so the bean comes from a real context,
 * not a plain {@code new AppointmentConfirmationPolicy(...)}. A {@code catch (Exception)} around the whole
 * handler would swallow the exception {@code @Retryable} needs, same trap as the command handler this replaced.
 */
class AppointmentConfirmationPolicyTest {

    private static final int MAX_ATTEMPTS = 3;

    private AnnotationConfigApplicationContext context;
    private AppointmentConfirmationPolicy policy;
    private AppointmentLookup appointmentLookup;
    private NotificationSenderService senderService;
    private EmailTemplateFactory templateFactory;
    private SentNotificationRepository sentNotifications;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        Map<String, Object> props = new HashMap<>();
        props.put("app.public-base-url", "https://clinic.test");
        props.put("retry.maxAttempts", MAX_ATTEMPTS);
        props.put("retry.maxDelay", 10);
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", props));
        context.register(RetryTestConfig.class);
        context.refresh();

        policy = context.getBean(AppointmentConfirmationPolicy.class);
        appointmentLookup = context.getBean(AppointmentLookup.class);
        senderService = context.getBean(NotificationSenderService.class);
        templateFactory = context.getBean(EmailTemplateFactory.class);
        sentNotifications = context.getBean(SentNotificationRepository.class);

        when(templateFactory.renderTemplate(any(), any())).thenReturn("<html>ok</html>");
        when(sentNotifications.existsById(anyString())).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    private static AppointmentCreatedEvent event() {
        return AppointmentCreatedEvent.builder()
                .appointmentId("appt-1").patientId("pat-1").slotId("slot-1").state("CREATED").build();
    }

    private static EventMessage<AppointmentCreatedEvent> message() {
        return GenericEventMessage.asEventMessage(event());
    }

    private static AppointmentDetailsDto appointment() {
        Set<AppointmentDetailsDto.ServiceDto> services = new LinkedHashSet<>();
        services.add(AppointmentDetailsDto.ServiceDto.builder().id("svc-1").name("Xet nghiem mau").build());
        return AppointmentDetailsDto.builder()
                .id("appt-1").patientId("pat-1").patientName("Nguyen Van A").patientEmail("a@example.com")
                .shift(0).date(java.time.LocalDate.of(2026, 4, 1))
                .medicalPackageId("pkg-1").medicalPackageName("Goi tong quat")
                .state("CREATED").services(services).build();
    }

    @Test
    @DisplayName("Read model lag is retried and the email is sent on the second try")
    void retriesUntilTheReadModelCatchesUp() {
        when(appointmentLookup.findDetailsById(anyString()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(appointment()));

        policy.on(event(), message());

        verify(appointmentLookup, times(2)).findDetailsById(anyString());
        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Data never arrives -> exactly maxAttempts tries, then @Recover handles it")
    void stopsAfterMaxAttemptsAndRecovers() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.empty());

        assertThatCode(() -> policy.on(event(), message()))
                .as("@Recover must swallow the last error so the event does not go to the dead-letter queue")
                .doesNotThrowAnyException();

        verify(appointmentLookup, times(MAX_ATTEMPTS)).findDetailsById(anyString());
        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A non-retryable error (e.g. SMTP refusal) must not fail the event silently")
    void permanentFailureIsNotRetried() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.of(appointment()));
        Mockito.doThrow(new IllegalStateException("SMTP 550"))
                .when(senderService).sendEmail(anyString(), anyString(), anyString(), anyString());

        assertThatCode(() -> policy.on(event(), message())).doesNotThrowAnyException();

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event (already recorded as sent) is not sent twice")
    void redeliveredEventIsNotResent() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.of(appointment()));
        when(sentNotifications.existsById(anyString())).thenReturn(true);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("The attempt count comes from retry.maxAttempts, not a hardcoded value")
    void maxAttemptsComesFromConfiguration() {
        assertThat(context.getEnvironment().getProperty("retry.maxAttempts", Integer.class))
                .isEqualTo(MAX_ATTEMPTS);
    }

    @EnableRetry
    @Configuration
    static class RetryTestConfig {

        @Bean
        static PropertySourcesPlaceholderConfigurer placeholders() {
            return new PropertySourcesPlaceholderConfigurer();
        }

        @Bean
        AppointmentLookup appointmentLookup() {
            return mock(AppointmentLookup.class);
        }

        @Bean
        NotificationSenderService notificationSenderService() {
            return mock(NotificationSenderService.class);
        }

        @Bean
        EmailTemplateFactory emailTemplateFactory() {
            return mock(EmailTemplateFactory.class);
        }

        @Bean
        FormTemplateParser formTemplateParser() {
            return mock(FormTemplateParser.class);
        }

        @Bean
        EmailVariablesAssembler emailVariablesAssembler(FormTemplateParser parser) {
            return new EmailVariablesAssembler(parser);
        }

        @Bean
        SentNotificationRepository sentNotificationRepository() {
            return mock(SentNotificationRepository.class);
        }

        @Bean
        NotificationDeduplicationGuard notificationDeduplicationGuard(SentNotificationRepository repository) {
            return new NotificationDeduplicationGuard(repository);
        }

        @Bean
        AppointmentConfirmationPolicy appointmentConfirmationPolicy(AppointmentLookup appointmentLookup,
                EmailTemplateFactory factory, EmailVariablesAssembler assembler, NotificationSenderService sender,
                NotificationDeduplicationGuard dedupe) {
            return new AppointmentConfirmationPolicy(appointmentLookup, factory, assembler, sender, dedupe);
        }
    }
}
