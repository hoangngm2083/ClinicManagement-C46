package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.appointment.application.service.AppointmentContractReader;
import com.clinic.c46.booking.appointment.infrastructure.adapter.exception.DataNotFoundRetryableException;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.query.GetAppointmentByPatientIdAndDateQuery;
import com.clinic.c46.booking.contract.query.GetAppointmentDetailsByIdQuery;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Answers other contexts' questions about appointments; the user-facing reads are {@code AppointmentReadService}. */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentQueryHandler {

    private final AppointmentContractReader reader;
    private final PatientReadService patientReadService;

    /**
     * Synchronous on purpose: the read model can lag behind the event that triggered the caller, and Spring Retry only
     * sees an exception thrown out of the method body, not one raised inside a future's callback.
     */
    @QueryHandler
    @Retryable(retryFor = DataNotFoundRetryableException.class, maxAttemptsExpression = "${retry.maxAttempts}", backoff = @Backoff(maxDelayExpression = "${retry.maxDelay}"))
    public Optional<AppointmentDetailsDto> handle(GetAppointmentDetailsByIdQuery q) {
        return reader.findView(q.appointmentId()).map(view -> {
            PatientInfo patient = patientReadService.findById(view.getPatientId())
                    .orElseThrow(() -> {
                        log.warn("[AppointmentQueryHandler] Patient not found: {}, will retry", view.getPatientId());
                        return new DataNotFoundRetryableException("Patient not found: " + view.getPatientId());
                    });
            return reader.toContract(view, patient.email());
        });
    }

    @Recover
    public Optional<AppointmentDetailsDto> recover(DataNotFoundRetryableException e,
            GetAppointmentDetailsByIdQuery q) {
        log.error(
                "[AppointmentQueryHandler] Failed to get appointment details after retries for appointmentId: {}, reason: {}",
                q.appointmentId(), e.getMessage(), e);
        return Optional.empty();
    }

    @QueryHandler
    public Optional<AppointmentDetailsDto> handle(GetAppointmentByPatientIdAndDateQuery q) {
        return reader.findByPatientAndDate(q.patientId(), q.date());
    }
}
