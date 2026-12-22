package com.clinic.c46.booking.catalog.domain.query;

import lombok.Builder;

@Builder
public record ExistsMedicalPackageByIdQuery(String medicalPackageId) {
}
