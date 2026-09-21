package com.clinic.c46.clinical.workflow.infrastructure.adapter.controller.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record CreateMedicalFormRequest(@NotBlank String patientId, @NotEmpty Set<String> medicalPackageIds) {
}
