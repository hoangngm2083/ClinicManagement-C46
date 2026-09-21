package com.clinic.c46.booking.contract.event;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record MedicalPackagePriceUpdatedEvent(String medicalPackageId, int newPriceVersion, BigDecimal newPrice) {
}
