package com.clinic.c46.clinical.patient.infrastructure.adapter.axon.query;

import com.clinic.c46.clinical.contract.dto.PatientDto;
import com.clinic.c46.clinical.contract.query.FindActivePatientsQuery;
import com.clinic.c46.clinical.contract.query.FindPatientByIdQuery;
import com.clinic.c46.clinical.contract.query.FindPatientIdByIdentityQuery;
import com.clinic.c46.clinical.patient.application.dto.PatientInfo;
import com.clinic.c46.clinical.patient.application.port.in.PatientReadService;
import com.clinic.c46.clinical.patient.application.port.in.PatientService;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Optional;

/** Answers other contexts' questions about patients. */
@Component
@RequiredArgsConstructor
public class PatientQueryHandler {

    private final PatientReadService patientReadService;
    private final PatientService patientService;

    @QueryHandler
    public Optional<PatientDto> handle(FindPatientByIdQuery query) {
        return patientReadService.findById(query.patientId())
                .map(PatientQueryHandler::toContract);
    }

    @QueryHandler
    public Optional<String> handle(FindPatientIdByIdentityQuery query) {
        return patientService.findIdByIdentity(query.name(), query.phone());
    }

    @QueryHandler
    public List<PatientDto> handle(FindActivePatientsQuery query) {
        return patientReadService.findAllActive()
                .stream()
                .map(PatientQueryHandler::toContract)
                .toList();
    }

    private static PatientDto toContract(PatientInfo info) {
        return PatientDto.builder()
                .patientId(info.patientId())
                .name(info.name())
                .email(info.email())
                .phone(info.phone())
                .active(info.active())
                .build();
    }
}
