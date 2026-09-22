package com.clinic.c46.clinical.workflow.infrastructure.adapter.external.booking;

import com.clinic.c46.booking.contract.query.ExistsPatientByIdQuery;
import com.clinic.c46.clinical.workflow.application.port.out.PatientDirectory;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BookingPatientAdapter implements PatientDirectory {

    private final QueryGateway queryGateway;

    @Override
    public boolean exists(String patientId) {
        return queryGateway.query(ExistsPatientByIdQuery.builder()
                        .patientId(patientId)
                        .build(), ResponseTypes.instanceOf(Boolean.class))
                .join();
    }
}
