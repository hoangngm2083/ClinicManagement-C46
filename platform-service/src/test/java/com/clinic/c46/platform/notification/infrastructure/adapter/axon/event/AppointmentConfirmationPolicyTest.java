package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static com.clinic.c46.platform.notification.infrastructure.adapter.axon.event.NotificationPolicyTestConfig.MAX_ATTEMPTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.event.BookingCompletedEvent;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.application.service.notification.SentNotificationLedger;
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

/**
 * The confirmation email hangs off {@code BookingCompletedEvent}, not {@code AppointmentCreatedEvent}: the saga
 * can still compensate the whole booking after the appointment exists, and a confirmation for a booking that was
 * then rejected cannot be taken back.
 */
class AppointmentConfirmationPolicyTest {

    private AnnotationConfigApplicationContext context;
    private AppointmentConfirmationPolicy policy;
    private AppointmentLookup appointmentLookup;
    private NotificationSenderService senderService;
    private SentNotificationLedger ledger;

    @BeforeEach
    void setUp() {
        context = NotificationPolicyTestConfig.start();
        policy = context.getBean(AppointmentConfirmationPolicy.class);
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

    private static BookingCompletedEvent event() {
        return BookingCompletedEvent.builder()
                .bookingId("booking-1").appointmentId("appt-1").patientId("pat-1").build();
    }

    private static EventMessage<BookingCompletedEvent> message() {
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
    @DisplayName("A refused send is not retried and does not fail the handler")
    void permanentFailureIsNotRetried() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.of(appointment()));
        Mockito.doThrow(new IllegalStateException("SMTP 550"))
                .when(senderService).sendEmail(anyString(), anyString(), anyString(), anyString());

        assertThatCode(() -> policy.on(event(), message())).doesNotThrowAnyException();

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event (already claimed) is not sent twice")
    void redeliveredEventIsNotResent() {
        when(appointmentLookup.findDetailsById(anyString())).thenReturn(Optional.of(appointment()));
        when(ledger.claim(anyString(), anyString())).thenReturn(false);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("The attempt count comes from retry.maxAttempts, not a hardcoded value")
    void maxAttemptsComesFromConfiguration() {
        assertThat(context.getEnvironment().getProperty("retry.maxAttempts", Integer.class))
                .isEqualTo(MAX_ATTEMPTS);
    }
}
