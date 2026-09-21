package com.clinic.c46.booking.appointment.domain.query;

import lombok.Builder;

@Builder
public record GetBookingStatusByIdQuery(String bookingId) {
}
