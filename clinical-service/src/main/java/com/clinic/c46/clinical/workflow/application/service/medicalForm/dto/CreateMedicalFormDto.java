package com.clinic.c46.clinical.workflow.application.service.medicalForm.dto;


import java.util.Set;


public record CreateMedicalFormDto(
        String patientId,
        Set<String> medicalPackageIds
) {
}