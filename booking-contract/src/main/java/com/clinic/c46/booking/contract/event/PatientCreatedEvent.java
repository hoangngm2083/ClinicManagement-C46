package com.clinic.c46.booking.contract.event;


import lombok.Builder;

@Builder
public record PatientCreatedEvent(String patientId, String name, String phone, String email) {
}
