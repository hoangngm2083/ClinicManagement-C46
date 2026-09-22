package com.clinic.c46.booking.appointment.application.dto;

import java.time.LocalDate;

public record AppointmentSearchCriteria(
        int page,
        int size,
        String sortBy,
        String sort,
        String keyword,
        String state,
        LocalDate dateFrom,
        LocalDate dateTo) {
}
