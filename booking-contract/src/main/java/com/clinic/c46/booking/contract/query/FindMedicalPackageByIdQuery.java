package com.clinic.c46.booking.contract.query;


import lombok.Builder;

@Builder
public record FindMedicalPackageByIdQuery(String medicalPackageId) {
}
