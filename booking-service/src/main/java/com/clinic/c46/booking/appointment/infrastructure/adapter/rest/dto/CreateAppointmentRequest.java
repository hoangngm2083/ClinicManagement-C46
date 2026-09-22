package com.clinic.c46.booking.appointment.infrastructure.adapter.rest.dto;

import lombok.Data;

@Data
public class CreateAppointmentRequest {
    private String patientId;
    private String slotId;
}
