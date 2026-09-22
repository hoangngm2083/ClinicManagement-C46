package com.clinic.c46.booking.catalog.infrastructure.adapter.rest.dto;

import lombok.Data;

import java.util.Set;

@Data
public class UpdateMedicalPackageInfoRequest {
    @jakarta.validation.constraints.NotBlank(message = "Name cannot be empty")
    private String name;
    
    private String description;
    
    private String image;
    
    private Set<String> serviceIds;
}
