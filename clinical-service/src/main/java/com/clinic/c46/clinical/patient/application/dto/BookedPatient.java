package com.clinic.c46.clinical.patient.application.dto;

/** The patient as a finished booking knows them. */
public record BookedPatient(String patientId, String bookingId, String appointmentId) {
}
