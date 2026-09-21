package com.clinic.c46.booking.contract.event;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;

@Builder
public record MedicalServiceCreatedEvent(String medicalServiceId, String name, String description,
        int processingPriority, String departmentId, JsonNode formTemplate) {
}
