package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static com.clinic.c46.platform.notification.infrastructure.adapter.axon.event.NotificationPolicyTestConfig.MAX_ATTEMPTS;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.event.AppointmentRemindedEvent;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.application.service.notification.SentNotificationLedger;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.util.Optional;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class AppointmentReminderPolicyTest {

    private AnnotationConfigApplicationContext context;
    private AppointmentReminderPolicy policy;
    private AppointmentLookup appointmentLookup;
    private NotificationSenderService senderService;
    private SentNotificationLedger ledger;

    @BeforeEach
    void setUp() {
        context = NotificationPolicyTestConfig.start();
        policy = context.getBean(AppointmentReminderPolicy.class);
        appointmentLookup = context.getBean(AppointmentLookup.class);
        senderService = context.getBean(NotificationSenderService.class);
        ledger = context.getBean(SentNotificationLedger.class);

        when(context.getBean(EmailTemplateFactory.class).renderTemplate(any(), any())).thenReturn("<html>ok</html>");
        when(ledger.claim(anyString(), anyString())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    private static AppointmentRemindedEvent event() {
        return new AppointmentRemindedEvent("appt-1");
    }

    private static EventMessage<AppointmentRemindedEvent> message() {
        return GenericEventMessage.asEventMessage(event());
    }

    private static AppointmentDetailsDto appointment() {
        return AppointmentDetailsDto.builder()
                .id("appt-1").patientId("pat-1").patientName("Nguyen Van A").patientEmail("a@example.com")
                .shift(0).date(java.time.LocalDate.of(2026, 4, 1)).medicalPackageName("Goi tong quat")
                .state("CREATED").build();
    }

    @Test
    @DisplayName("Data available -> the reminder email is sent once")
    void sendsTheReminderEmail() {
        when(appointmentLookup.findDetailsById("appt-1")).thenReturn(Optional.of(appointment()));

        policy.on(event(), message());

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event (already claimed) is not sent twice")
    void redeliveredEventIsNotResent() {
        when(appointmentLookup.findDetailsById("appt-1")).thenReturn(Optional.of(appointment()));
        when(ledger.claim(anyString(), anyString())).thenReturn(false);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Data never arrives -> exactly maxAttempts tries, then @Recover handles it")
    void stopsAfterMaxAttemptsAndRecovers() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.empty());

        assertThatCode(() -> policy.on(event(), message())).doesNotThrowAnyException();

        verify(appointmentLookup, times(MAX_ATTEMPTS)).findDetailsById(anyString());
        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
