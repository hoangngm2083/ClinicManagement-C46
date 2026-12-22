package com.clinic.c46.booking.patient.infrastructure.adapter.axon.query;


import com.clinic.c46.booking.contract.dto.PatientDto;
import com.clinic.c46.booking.patient.domain.query.ExistsPatientByIdQuery;
import com.clinic.c46.booking.patient.domain.query.FindPatientByIdQuery;
import com.clinic.c46.booking.patient.domain.query.GetAllPatientsQuery;
import com.clinic.c46.booking.patient.domain.query.GetPatientByIdQuery;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import com.clinic.c46.booking.patient.application.port.out.PatientViewRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Answers other contexts' questions about patients.
 *
 * <p>Only this class knows the contract shape: the read side speaks {@link PatientInfo}, so publishing a new field to
 * other contexts is a decision made here and not a side effect of adding a column.
 */
@Service
@RequiredArgsConstructor
public class PatientQueryHandler {

    private final PatientViewRepository repository;
    private final PatientReadService patientReadService;

    /** The caller expects the patient to exist; use {@link FindPatientByIdQuery} when absence is a valid answer. */
    @QueryHandler
    public PatientDto handle(GetPatientByIdQuery query) {
        return patientReadService.findById(query.patientId())
                .map(PatientQueryHandler::toContract)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
    }

    @QueryHandler
    public Optional<PatientDto> handle(FindPatientByIdQuery query) {
        return patientReadService.findById(query.patientId())
                .map(PatientQueryHandler::toContract);
    }

    @QueryHandler
    public List<PatientDto> handle(GetAllPatientsQuery query) {
        return patientReadService.findAllActive()
                .stream()
                .map(PatientQueryHandler::toContract)
                .toList();
    }

    @QueryHandler
    public boolean handle(ExistsPatientByIdQuery query) {
        return repository.existsById(query.patientId());
    }

    private static PatientDto toContract(PatientInfo info) {
        return PatientDto.builder()
                .patientId(info.patientId())
                .name(info.name())
                .email(info.email())
                .phone(info.phone())
                .build();
    }
}
