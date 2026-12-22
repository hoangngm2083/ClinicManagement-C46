package com.clinic.c46.clinical.contract.dto;

import lombok.Builder;

/** {@code active} is false for a deleted patient, whose record stays readable. */
@Builder
public record PatientDto(String patientId, String name, String email, String phone, boolean active) {
}
