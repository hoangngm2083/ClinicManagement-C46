package com.clinic.c46.booking.catalog.infrastructure.adapter.rest.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

@Data
public class UpdateMedicalServiceRequest {
    @jakarta.validation.constraints.NotBlank(message = "Name cannot be empty")
    private String name;
    private String description;
    private String departmentId;
    private Integer processingPriority;
    private JsonNode formTemplate;
}
