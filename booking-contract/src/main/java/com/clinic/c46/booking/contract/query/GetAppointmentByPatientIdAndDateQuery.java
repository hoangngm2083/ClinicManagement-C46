package com.clinic.c46.booking.contract.query;

import lombok.Builder;

import java.time.LocalDate;

@Builder
public record GetAppointmentByPatientIdAndDateQuery(String patientId, LocalDate date) {
}



