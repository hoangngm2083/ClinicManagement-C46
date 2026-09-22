package com.clinic.c46.clinical.workflow.infrastructure.adapter.external.booking;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.query.GetAppointmentByPatientIdAndDateQuery;
import com.clinic.c46.clinical.workflow.application.port.out.AppointmentLookup;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class BookingAppointmentAdapter implements AppointmentLookup {

    private final QueryGateway queryGateway;

    @Override
    public Optional<AppointmentDetailsDto> findByPatientAndDate(String patientId, LocalDate date) {
        return queryGateway.query(GetAppointmentByPatientIdAndDateQuery.builder()
                        .patientId(patientId)
                        .date(date)
                        .build(), ResponseTypes.optionalInstanceOf(AppointmentDetailsDto.class))
                .join();
    }
}
