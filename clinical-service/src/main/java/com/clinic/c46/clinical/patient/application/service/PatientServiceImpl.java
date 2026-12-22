package com.clinic.c46.clinical.patient.application.service;

import com.clinic.c46.clinical.contract.patient.PatientIdentityKey;
import com.clinic.c46.clinical.patient.application.dto.BookedPatient;
import com.clinic.c46.clinical.patient.application.dto.PatientInput;
import com.clinic.c46.clinical.patient.application.port.in.PatientService;
import com.clinic.c46.clinical.patient.application.port.out.PatientIdentityRepository;
import com.clinic.c46.clinical.patient.domain.command.DeletePatientCommand;
import com.clinic.c46.clinical.patient.domain.command.RegisterPatientCommand;
import com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection.PatientIdentity;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PatientServiceImpl implements PatientService {

    private final CommandGateway commandGateway;
    private final PatientIdentityRepository identities;

    @Override
    public String register(PatientInput input) {
        String patientId = claim(input.name(), input.phone(), UUID.randomUUID().toString());
        commandGateway.sendAndWait(command(patientId, input)
                .build());
        return patientId;
    }

    @Override
    public void registerFromBooking(BookedPatient booked, PatientInput input) {
        String patientId = claim(input.name(), input.phone(), booked.patientId());
        commandGateway.sendAndWait(command(patientId, input)
                .bookedPatientId(booked.patientId())
                .bookingId(booked.bookingId())
                .appointmentId(booked.appointmentId())
                .build());
    }

    @Override
    public Optional<String> findIdByIdentity(String name, String phone) {
        return PatientIdentityKey.of(name, phone)
                .flatMap(identities::findById)
                .map(PatientIdentity::getPatientId);
    }

    @Override
    public void deletePatient(String patientId) {
        commandGateway.sendAndWait(new DeletePatientCommand(patientId));
    }

    private String claim(String name, String phone, String candidateId) {
        return PatientIdentityKey.of(name, phone)
                .map(key -> {
                    identities.claim(key, candidateId);
                    return identities.findById(key)
                            .map(PatientIdentity::getPatientId)
                            .orElse(candidateId);
                })
                .orElse(candidateId);
    }

    private static RegisterPatientCommand.RegisterPatientCommandBuilder command(String patientId, PatientInput input) {
        return RegisterPatientCommand.builder()
                .patientId(patientId)
                .name(input.name())
                .phone(input.phone())
                .email(input.email());
    }
}
