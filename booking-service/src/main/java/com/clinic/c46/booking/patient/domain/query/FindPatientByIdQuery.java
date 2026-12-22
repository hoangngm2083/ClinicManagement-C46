package com.clinic.c46.booking.patient.domain.query;


import lombok.Builder;

@Builder
public record FindPatientByIdQuery(String patientId) {
}
