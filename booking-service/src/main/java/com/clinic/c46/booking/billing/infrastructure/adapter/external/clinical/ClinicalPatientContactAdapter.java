package com.clinic.c46.booking.billing.infrastructure.adapter.external.clinical;

import com.clinic.c46.booking.billing.application.port.out.PatientContactLookup;
import com.clinic.c46.clinical.contract.dto.PatientDto;
import com.clinic.c46.clinical.contract.query.FindPatientByIdQuery;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class ClinicalPatientContactAdapter implements PatientContactLookup {

    private final QueryGateway queryGateway;

    @Override
    public CompletableFuture<Optional<PatientDto>> findContact(String patientId) {
        return queryGateway.query(new FindPatientByIdQuery(patientId),
                ResponseTypes.optionalInstanceOf(PatientDto.class));
    }
}
