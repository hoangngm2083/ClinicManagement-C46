package com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.factory;

import com.clinic.c46.platform.notification.infrastructure.adapter.strategy.email.template.EmailTemplate;
import com.clinic.c46.platform.notification.application.service.notification.dto.EmailTemplateVariables;

public interface EmailTemplateFactory {
    String renderTemplate(EmailTemplate template, EmailTemplateVariables variables);
}
