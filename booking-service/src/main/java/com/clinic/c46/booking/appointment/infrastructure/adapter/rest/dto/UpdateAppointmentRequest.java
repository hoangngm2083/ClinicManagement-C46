package com.clinic.c46.booking.appointment.infrastructure.adapter.rest.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class UpdateAppointmentRequest {
    private int shift;
    private LocalDate date;
    private String patientName;
    private String patientId;
    private String medicalPackageId;
    private String state;
}
