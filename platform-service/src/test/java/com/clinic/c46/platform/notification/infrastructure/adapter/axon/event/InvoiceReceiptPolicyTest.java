package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.event.InvoicePaidEvent;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.application.port.out.InvoiceLookup;
import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationDeduplicationGuard;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Optional;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InvoiceReceiptPolicyTest {

    private InvoiceLookup invoiceLookup;
    private NotificationSenderService senderService;
    private SentNotificationRepository sentNotifications;
    private InvoiceReceiptPolicy policy;

    @BeforeEach
    void setUp() {
        invoiceLookup = mock(InvoiceLookup.class);
        senderService = mock(NotificationSenderService.class);
        sentNotifications = mock(SentNotificationRepository.class);
        EmailTemplateFactory templateFactory = mock(EmailTemplateFactory.class);
        when(templateFactory.renderTemplate(any(), any())).thenReturn("<html>ok</html>");

        policy = new InvoiceReceiptPolicy(invoiceLookup, templateFactory,
                new EmailVariablesAssembler(mock(FormTemplateParser.class)), senderService,
                new NotificationDeduplicationGuard(sentNotifications));
    }

    private static InvoicePaidEvent event() {
        return InvoicePaidEvent.builder().invoiceId("inv-1").transactionId("tx-1").build();
    }

    private static EventMessage<InvoicePaidEvent> message() {
        return GenericEventMessage.asEventMessage(event());
    }

    private static InvoiceDetailsDto invoice(String email) {
        return InvoiceDetailsDto.builder()
                .invoiceId("inv-1").patientId("pat-1").patientName("Nguyen Van A").patientEmail(email)
                .patientPhone("0900000000").medicalPackages(new LinkedHashSet<>())
                .totalAmount(BigDecimal.valueOf(500_000)).status("PAYED").build();
    }

    @Test
    @DisplayName("Data available -> the receipt email is sent once")
    void sendsTheReceiptEmail() {
        when(invoiceLookup.findDetailsById("inv-1")).thenReturn(Optional.of(invoice("a@example.com")));
        when(sentNotifications.existsById(anyString())).thenReturn(false);

        policy.on(event(), message());

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event is not sent twice")
    void redeliveredEventIsNotResent() {
        when(invoiceLookup.findDetailsById("inv-1")).thenReturn(Optional.of(invoice("a@example.com")));
        when(sentNotifications.existsById(anyString())).thenReturn(true);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A missing patient email is skipped, not sent to an empty address")
    void skipsWhenPatientEmailIsMissing() {
        when(invoiceLookup.findDetailsById("inv-1")).thenReturn(Optional.of(invoice(null)));

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
