package com.clinic.c46.booking.patient.domain.event;


import lombok.Builder;

@Builder
public record PatientDeletedEvent (String patientId) {
}
