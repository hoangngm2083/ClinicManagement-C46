package com.clinic.c46.platform.notification.application.port.out;

import com.fasterxml.jackson.databind.JsonNode;

public interface FormTemplateParser {
    String parse(JsonNode formTemplate, JsonNode resultData);
}
