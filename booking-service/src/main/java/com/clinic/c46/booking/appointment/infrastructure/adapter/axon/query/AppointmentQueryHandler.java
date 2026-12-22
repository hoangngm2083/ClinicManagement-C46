package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.appointment.application.service.AppointmentContractReader;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.query.GetAppointmentByPatientIdAndDateQuery;
import com.clinic.c46.booking.contract.query.GetAppointmentDetailsByIdQuery;
import com.clinic.c46.booking.appointment.application.port.out.PatientDirectory;
import com.clinic.c46.clinical.contract.dto.PatientDto;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Answers other contexts' questions about appointments; the user-facing reads are {@code AppointmentReadService}. */
@Component
@RequiredArgsConstructor
public class AppointmentQueryHandler {

    private final AppointmentContractReader reader;
    private final PatientDirectory patientDirectory;

    @QueryHandler
    public Optional<AppointmentDetailsDto> handle(GetAppointmentDetailsByIdQuery q) {
        return reader.findView(q.appointmentId())
                .map(view -> reader.toContract(view, Optional.ofNullable(view.getPatientEmail())
                        // Appointments stored without an email.
                        .or(() -> patientDirectory.findById(view.getPatientId())
                                .map(PatientDto::email))
                        .orElse(null)));
    }

    @QueryHandler
    public Optional<AppointmentDetailsDto> handle(GetAppointmentByPatientIdAndDateQuery q) {
        return reader.findByPatientAndDate(q.patientId(), q.date());
    }
}
