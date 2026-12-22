package com.clinic.c46.clinical.patient.infrastructure.adapter.rest.dto;

import com.clinic.c46.clinical.patient.application.dto.PatientInfo;

public record PatientResponse(String patientId, String name, String email, String phone) {
    public static PatientResponse of(PatientInfo info) {
        return new PatientResponse(info.patientId(), info.name(), info.email(), info.phone());
    }
}
