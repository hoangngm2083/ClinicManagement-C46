package com.clinic.c46.platform.notification.infrastructure.adapter.axon.event;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.event.ExaminationCompletedEvent;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
import com.clinic.c46.platform.notification.application.port.out.FormTemplateParser;
import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationDeduplicationGuard;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import java.util.List;
import java.util.Optional;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExamResultNotificationPolicyTest {

    private ExamLookup examLookup;
    private NotificationSenderService senderService;
    private SentNotificationRepository sentNotifications;
    private ExamResultNotificationPolicy policy;

    @BeforeEach
    void setUp() {
        examLookup = mock(ExamLookup.class);
        senderService = mock(NotificationSenderService.class);
        sentNotifications = mock(SentNotificationRepository.class);
        EmailTemplateFactory templateFactory = mock(EmailTemplateFactory.class);
        when(templateFactory.renderTemplate(any(), any())).thenReturn("<html>ok</html>");

        policy = new ExamResultNotificationPolicy(examLookup, templateFactory,
                new EmailVariablesAssembler(mock(FormTemplateParser.class)), senderService,
                new NotificationDeduplicationGuard(sentNotifications));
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
        when(sentNotifications.existsById(anyString())).thenReturn(false);

        policy.on(event(), message());

        verify(senderService, times(1)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A redelivered event is not sent twice")
    void redeliveredEventIsNotResent() {
        when(examLookup.findDetailsById("exam-1")).thenReturn(Optional.of(exam()));
        when(sentNotifications.existsById(anyString())).thenReturn(true);

        policy.on(event(), message());

        verify(senderService, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
