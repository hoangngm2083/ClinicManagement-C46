package com.clinic.c46.booking.patient.application.dto;

/** A patient as the rest of booking knows one; the contract DTO is derived from this, never the other way round. */
public record PatientInfo(String patientId, String name, String email, String phone) {
}
