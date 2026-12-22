package com.clinic.c46.clinical.patient.application.dto;

public record PatientInfo(String patientId, String name, String email, String phone, boolean active) {
}
