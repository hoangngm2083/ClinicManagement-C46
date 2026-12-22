package com.clinic.c46.booking.patient.domain.query;


import lombok.Builder;

@Builder
public record GetPatientByIdQuery(String patientId) {
}
