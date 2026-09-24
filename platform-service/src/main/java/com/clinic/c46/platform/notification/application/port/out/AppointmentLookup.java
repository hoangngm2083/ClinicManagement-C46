package com.clinic.c46.platform.notification.application.port.out;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;

import java.util.Optional;

/**
 * The appointment an email is about, which booking owns.
 *
 * <p>An empty answer is normal rather than exceptional: the command that asks for the email is sent from the same
 * transaction that produced the appointment, so the read model on the other side can still be catching up.
 */
public interface AppointmentLookup {

    Optional<AppointmentDetailsDto> findDetailsById(String appointmentId);
}
