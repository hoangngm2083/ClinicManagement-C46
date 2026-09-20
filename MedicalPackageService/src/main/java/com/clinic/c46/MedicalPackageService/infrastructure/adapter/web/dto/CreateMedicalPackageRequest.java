package com.clinic.c46.MedicalPackageService.infrastructure.adapter.web.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Set;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CreateMedicalPackageRequest {

    @jakarta.validation.constraints.NotBlank(message = "Name cannot be empty")
    @jakarta.validation.constraints.Size(max = 255, message = "Name must not exceed 255 characters")
    private String name;

    @jakarta.validation.constraints.Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @jakarta.validation.constraints.NotEmpty(message = "Service IDs list cannot be empty")
    private Set<String> serviceIds;

    @jakarta.validation.constraints.NotNull(message = "Price cannot be null")
    @jakarta.validation.constraints.Min(value = 0, message = "Price must be non-negative")
    private BigDecimal price;

    private String image;
}
