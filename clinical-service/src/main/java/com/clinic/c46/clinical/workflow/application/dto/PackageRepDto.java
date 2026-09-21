package com.clinic.c46.clinical.workflow.application.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.Set;

@Builder
public record PackageRepDto(String id, BigDecimal price, int priceVersion, Set<ServiceRepDto> services) {
}
