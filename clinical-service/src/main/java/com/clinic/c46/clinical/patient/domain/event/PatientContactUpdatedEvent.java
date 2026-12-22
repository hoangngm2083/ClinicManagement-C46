package com.clinic.c46.clinical.patient.domain.event;

public record PatientContactUpdatedEvent(String patientId, String name, String phone, String email) {
}
