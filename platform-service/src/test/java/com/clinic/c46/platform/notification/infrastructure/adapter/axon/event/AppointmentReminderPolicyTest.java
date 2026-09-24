package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.event.AppointmentRemindedEvent;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationDeduplicationGuard;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.util.Optional;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AppointmentReminderPolicyTest {

    private AppointmentLookup appointmentLookup;
    private NotificationSenderService senderService;
    private SentNotificationRepository sentNotifications;
    private AppointmentReminderPolicy policy;

    @BeforeEach
    void setUp() {
        appointmentLookup = mock(AppointmentLookup.class);
        senderService = mock(NotificationSenderService.class);
        sentNotifications = mock(SentNotificationRepository.class);
        EmailTemplateFactory templateFactory = mock(EmailTemplateFactory.class);
        when(templateFactory.renderTemplate(any(), any())).thenReturn("<html>ok</html>");

        policy = new AppointmentReminderPolicy(appointmentLookup, templateFactory,
                new EmailVariablesAssembler(mock(FormTemplateParser.class)), senderService,
                new NotificationDeduplicationGuard(sentNotifications));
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
        when(sentNotifications.existsById(anyString())).thenReturn(false);

        policy.on(event(), message());

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event is not sent twice")
    void redeliveredEventIsNotResent() {
        when(appointmentLookup.findDetailsById("appt-1")).thenReturn(Optional.of(appointment()));
        when(sentNotifications.existsById(anyString())).thenReturn(true);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
