package com.clinic.c46.booking.contract.event;

import lombok.Builder;

@Builder
public record MedicalPackageDeletedEvent(String medicalPackageId) {
}
