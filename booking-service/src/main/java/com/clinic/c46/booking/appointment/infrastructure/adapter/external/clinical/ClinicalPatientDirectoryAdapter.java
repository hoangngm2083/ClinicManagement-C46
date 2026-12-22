package com.clinic.c46.booking.appointment.infrastructure.adapter.external.clinical;

import com.clinic.c46.clinical.contract.dto.PatientDto;
import com.clinic.c46.clinical.contract.query.FindActivePatientsQuery;
import com.clinic.c46.clinical.contract.query.FindPatientByIdQuery;
import com.clinic.c46.clinical.contract.query.FindPatientIdByIdentityQuery;
import com.clinic.c46.booking.appointment.application.port.out.PatientDirectory;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class ClinicalPatientDirectoryAdapter implements PatientDirectory {

    private static final long TIMEOUT_SECONDS = 10;

    private final QueryGateway queryGateway;

    @Override
    public Optional<String> findIdByIdentity(String name, String phone) {
        return await(queryGateway.query(new FindPatientIdByIdentityQuery(name, phone),
                ResponseTypes.optionalInstanceOf(String.class)));
    }

    @Override
    public Optional<PatientDto> findById(String patientId) {
        return await(queryGateway.query(new FindPatientByIdQuery(patientId),
                ResponseTypes.optionalInstanceOf(PatientDto.class)));
    }

    @Override
    public List<PatientDto> findAllActive() {
        return await(queryGateway.query(new FindActivePatientsQuery(),
                ResponseTypes.multipleInstancesOf(PatientDto.class)));
    }

    private static <T> T await(CompletableFuture<T> answer) {
        return answer.orTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .join();
    }
}
