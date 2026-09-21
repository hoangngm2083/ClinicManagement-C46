package com.clinic.c46.booking.appointment.domain.query;


import lombok.AllArgsConstructor;
import lombok.Builder;

@Builder
@AllArgsConstructor
public class FindPatientBookingInProgressQuery {
    private String fingerprint;
}
