package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static com.clinic.c46.platform.notification.infrastructure.adapter.axon.event.NotificationPolicyTestConfig.MAX_ATTEMPTS;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.event.InvoicePaidEvent;
import com.clinic.c46.platform.notification.application.port.out.InvoiceLookup;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.application.service.notification.SentNotificationLedger;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Optional;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class InvoiceReceiptPolicyTest {

    private AnnotationConfigApplicationContext context;
    private InvoiceReceiptPolicy policy;
    private InvoiceLookup invoiceLookup;
    private NotificationSenderService senderService;
    private SentNotificationLedger ledger;

    @BeforeEach
    void setUp() {
        context = NotificationPolicyTestConfig.start();
        policy = context.getBean(InvoiceReceiptPolicy.class);
        invoiceLookup = context.getBean(InvoiceLookup.class);
        senderService = context.getBean(NotificationSenderService.class);
        ledger = context.getBean(SentNotificationLedger.class);

        when(context.getBean(EmailTemplateFactory.class).renderTemplate(any(), any())).thenReturn("<html>ok</html>");
        when(ledger.claim(anyString(), anyString())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        context.close();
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

        policy.on(event(), message());

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event (already claimed) is not sent twice")
    void redeliveredEventIsNotResent() {
        when(invoiceLookup.findDetailsById("inv-1")).thenReturn(Optional.of(invoice("a@example.com")));
        when(ledger.claim(anyString(), anyString())).thenReturn(false);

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

    @Test
    @DisplayName("Data never arrives -> exactly maxAttempts tries, then @Recover handles it")
    void stopsAfterMaxAttemptsAndRecovers() {
        when(invoiceLookup.findDetailsById(anyString())).thenReturn(Optional.empty());

        assertThatCode(() -> policy.on(event(), message())).doesNotThrowAnyException();

        verify(invoiceLookup, times(MAX_ATTEMPTS)).findDetailsById(anyString());
        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
