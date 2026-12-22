package com.clinic.c46.clinical.patient.infrastructure.adapter.axon.event;

import com.clinic.c46.booking.contract.event.BookingCompletedEvent;
import com.clinic.c46.clinical.patient.application.dto.BookedPatient;
import com.clinic.c46.clinical.patient.application.dto.PatientInput;
import com.clinic.c46.clinical.patient.application.port.in.PatientService;
import lombok.RequiredArgsConstructor;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/** Takes over the patient of a finished booking. */
@Component
@RequiredArgsConstructor
@ProcessingGroup("patient-booking-registration")
public class BookingPatientRegistration {

    private final PatientService patientService;

    @EventHandler
    public void on(BookingCompletedEvent event) {
        // Events stored before bookings carried contact details have nothing to register.
        if (event.name() == null) {
            return;
        }
        patientService.registerFromBooking(
                new BookedPatient(event.patientId(), event.bookingId(), event.appointmentId()),
                new PatientInput(event.name(), event.email(), event.phone()));
    }
}
