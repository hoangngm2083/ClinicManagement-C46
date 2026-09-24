package com.clinic.c46.clinical.workflow.application.port.out;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;

import java.time.LocalDate;
import java.util.Optional;

/** The appointment a walk-in patient booked for a day, which booking owns; the saga needs its price snapshot. */
public interface AppointmentLookup {

    Optional<AppointmentDetailsDto> findByPatientAndDate(String patientId, LocalDate date);
}
