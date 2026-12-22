package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static org.mockito.Mockito.mock;

import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.application.port.out.InvoiceLookup;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationDeduplicationGuard;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.application.service.notification.SentNotificationLedger;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.util.HashMap;
import java.util.Map;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;
import org.springframework.retry.annotation.EnableRetry;

/**
 * A real context for the notification policies, shared by their tests.
 *
 * <p>{@code @Retryable} and {@code @Recover} only work through the Spring AOP proxy: a plain
 * {@code new SomePolicy(...)} proves nothing about how many attempts are made, and a {@code @Recover} whose
 * parameters do not match is never found - the exception then escapes the handler and the event is parked.
 */
@EnableRetry
@Configuration
class NotificationPolicyTestConfig {

    static final int MAX_ATTEMPTS = 3;

    static AnnotationConfigApplicationContext start() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        Map<String, Object> properties = new HashMap<>();
        properties.put("app.public-base-url", "https://clinic.test");
        properties.put("retry.maxAttempts", MAX_ATTEMPTS);
        properties.put("retry.maxDelay", 10);
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", properties));
        context.register(NotificationPolicyTestConfig.class);
        context.refresh();
        return context;
    }

    @Bean
    static PropertySourcesPlaceholderConfigurer placeholders() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    AppointmentLookup appointmentLookup() {
        return mock(AppointmentLookup.class);
    }

    @Bean
    InvoiceLookup invoiceLookup() {
        return mock(InvoiceLookup.class);
    }

    @Bean
    ExamLookup examLookup() {
        return mock(ExamLookup.class);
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

    /** Mocked, not backed by a database: {@code SentNotificationLedgerTest} is what covers the claim itself. */
    @Bean
    SentNotificationLedger sentNotificationLedger() {
        return mock(SentNotificationLedger.class);
    }

    @Bean
    NotificationDeduplicationGuard notificationDeduplicationGuard(SentNotificationLedger ledger) {
        return new NotificationDeduplicationGuard(ledger);
    }

    @Bean
    AppointmentConfirmationPolicy appointmentConfirmationPolicy(AppointmentLookup appointmentLookup,
            EmailTemplateFactory factory, EmailVariablesAssembler assembler, NotificationSenderService sender,
            NotificationDeduplicationGuard dedupe) {
        return new AppointmentConfirmationPolicy(appointmentLookup, factory, assembler, sender, dedupe);
    }

    @Bean
    AppointmentReminderPolicy appointmentReminderPolicy(AppointmentLookup appointmentLookup,
            EmailTemplateFactory factory, EmailVariablesAssembler assembler, NotificationSenderService sender,
            NotificationDeduplicationGuard dedupe) {
        return new AppointmentReminderPolicy(appointmentLookup, factory, assembler, sender, dedupe);
    }

    @Bean
    ExamResultNotificationPolicy examResultNotificationPolicy(ExamLookup examLookup, EmailTemplateFactory factory,
            EmailVariablesAssembler assembler, NotificationSenderService sender,
            NotificationDeduplicationGuard dedupe) {
        return new ExamResultNotificationPolicy(examLookup, factory, assembler, sender, dedupe);
    }

    @Bean
    InvoiceReceiptPolicy invoiceReceiptPolicy(InvoiceLookup invoiceLookup, EmailTemplateFactory factory,
            EmailVariablesAssembler assembler, NotificationSenderService sender,
            NotificationDeduplicationGuard dedupe) {
        return new InvoiceReceiptPolicy(invoiceLookup, factory, assembler, sender, dedupe);
    }
}
