package com.clinic.c46.booking.appointment.application.handler.query;

import com.clinic.c46.booking.appointment.application.repository.BookingStatusViewRepository;
import com.clinic.c46.booking.appointment.domain.query.GetBookingStatusByIdQuery;
import com.clinic.c46.booking.appointment.domain.view.BookingStatusView;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Service
public class BookingQueryHandler {
    private final BookingStatusViewRepository bookingStatusViewRepository;

    @QueryHandler
    public BookingStatusView handle(GetBookingStatusByIdQuery query) {
        return bookingStatusViewRepository.findById(query.bookingId())
                .orElse(null);
    }
}
