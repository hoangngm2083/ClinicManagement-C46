package com.clinic.c46.platform.notification.infrastructure.adapter.external.booking;

import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.contract.query.GetAppointmentDetailsByIdQuery;
import com.clinic.c46.platform.notification.application.port.out.AppointmentLookup;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class BookingAppointmentAdapter implements AppointmentLookup {

    private final QueryGateway queryGateway;

    @Override
    public Optional<AppointmentDetailsDto> findDetailsById(String appointmentId) {
        return queryGateway.query(new GetAppointmentDetailsByIdQuery(appointmentId),
                        ResponseTypes.optionalInstanceOf(AppointmentDetailsDto.class))
                .join();
    }
}
