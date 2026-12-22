package com.clinic.c46.clinical.contract.event;

import lombok.Builder;

@Builder
public record PatientCreatedEvent(String patientId, String name, String phone, String email) {
}
