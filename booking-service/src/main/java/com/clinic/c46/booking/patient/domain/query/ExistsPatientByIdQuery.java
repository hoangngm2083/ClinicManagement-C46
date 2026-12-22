package com.clinic.c46.booking.patient.domain.query;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record ExistsPatientByIdQuery(@NotBlank String patientId) {
}
