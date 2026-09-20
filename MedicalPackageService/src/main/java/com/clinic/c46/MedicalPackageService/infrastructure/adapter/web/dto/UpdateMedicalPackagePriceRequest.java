package com.clinic.c46.MedicalPackageService.infrastructure.adapter.web.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateMedicalPackagePriceRequest {
    @jakarta.validation.constraints.NotNull(message = "Price is required")
    @jakarta.validation.constraints.Min(value = 0, message = "Price must be greater than or equal to 0")
    private BigDecimal price;
}
