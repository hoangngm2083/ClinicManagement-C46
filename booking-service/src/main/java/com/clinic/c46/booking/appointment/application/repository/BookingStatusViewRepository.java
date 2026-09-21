package com.clinic.c46.booking.appointment.application.repository;

import com.clinic.c46.booking.appointment.domain.view.BookingStatusView;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingStatusViewRepository extends JpaRepository<BookingStatusView, String> {
}
