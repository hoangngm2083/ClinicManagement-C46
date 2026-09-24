package com.clinic.c46.platform.notification.infrastructure.adapter.axon.command;

import com.clinic.c46.platform.contract.command.SendOTPVerificationCommand;
import com.clinic.c46.platform.notification.application.service.notification.EmailVariablesAssembler;
import com.clinic.c46.platform.notification.application.service.notification.NotificationSenderService;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory.EmailTemplateFactory;
import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.template.EmailTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.springframework.stereotype.Component;

/**
 * The one notification still driven by a command, not an event (docs/refactor/03-step3-cross-bc-commands.md#3.3):
 * the OTP code is a secret that must never land in the event store, which every published event does. Every
 * other notification is a policy reacting to the business event it is about (see {@code application.policy}).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationCommandHandler {

    private final NotificationSenderService notificationSenderService;
    private final EmailTemplateFactory emailTemplateFactory;
    private final EmailVariablesAssembler variablesAssembler;

    @CommandHandler
    public void handle(SendOTPVerificationCommand command) {
        String html = emailTemplateFactory.renderTemplate(EmailTemplate.EMAIL_VERIFICATION,
                variablesAssembler.emailVerification(command.callbackUrl()));
        notificationSenderService.sendEmail(command.to(), command.to(),
                EmailTemplate.EMAIL_VERIFICATION.getSubject(), html);
    }
}
