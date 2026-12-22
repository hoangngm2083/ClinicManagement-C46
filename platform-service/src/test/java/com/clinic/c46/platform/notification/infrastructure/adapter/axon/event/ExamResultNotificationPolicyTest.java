package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static com.clinic.c46.platform.notification.infrastructure.adapter.axon.event.NotificationPolicyTestConfig.MAX_ATTEMPTS;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.event.ExaminationCompletedEvent;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.application.service.notification.SentNotificationLedger;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.util.List;
import java.util.Optional;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class ExamResultNotificationPolicyTest {

    private AnnotationConfigApplicationContext context;
    private ExamResultNotificationPolicy policy;
    private ExamLookup examLookup;
    private NotificationSenderService senderService;
    private SentNotificationLedger ledger;

    @BeforeEach
    void setUp() {
        context = NotificationPolicyTestConfig.start();
        policy = context.getBean(ExamResultNotificationPolicy.class);
        examLookup = context.getBean(ExamLookup.class);
        senderService = context.getBean(NotificationSenderService.class);
        ledger = context.getBean(SentNotificationLedger.class);

        when(context.getBean(EmailTemplateFactory.class).renderTemplate(any(), any())).thenReturn("<html>ok</html>");
        when(ledger.claim(anyString(), anyString())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    private static ExaminationCompletedEvent event() {
        return ExaminationCompletedEvent.builder().examinationId("exam-1").build();
    }

    private static EventMessage<ExaminationCompletedEvent> message() {
        return GenericEventMessage.asEventMessage(event());
    }

    private static ExamDetailsDto exam() {
        return ExamDetailsDto.builder()
                .id("exam-1").patientId("pat-1").patientName("Nguyen Van A").patientEmail("a@example.com")
                .medicalFormId("form-1").results(List.of()).build();
    }

    @Test
    @DisplayName("Data available -> the exam result email is sent once")
    void sendsTheExamResultEmail() {
        when(examLookup.findDetailsById("exam-1")).thenReturn(Optional.of(exam()));

        policy.on(event(), message());

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event (already claimed) is not sent twice")
    void redeliveredEventIsNotResent() {
        when(examLookup.findDetailsById("exam-1")).thenReturn(Optional.of(exam()));
        when(ledger.claim(anyString(), anyString())).thenReturn(false);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Data never arrives -> exactly maxAttempts tries, then @Recover handles it")
    void stopsAfterMaxAttemptsAndRecovers() {
        when(examLookup.findDetailsById(anyString())).thenReturn(Optional.empty());

        assertThatCode(() -> policy.on(event(), message())).doesNotThrowAnyException();

        verify(examLookup, times(MAX_ATTEMPTS)).findDetailsById(anyString());
        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
