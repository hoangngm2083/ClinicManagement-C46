package com.clinic.c46.platform.notification.application.service.notification.dto;

import lombok.Builder;

import java.util.HashMap;
import java.util.Map;


@Builder
public record EmailVerificationTemplateVariables(String callbackUrl) implements EmailTemplateVariables {

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("callbackUrl", callbackUrl);
        return map;
    }
}
