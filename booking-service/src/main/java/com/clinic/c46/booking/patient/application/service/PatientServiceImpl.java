package com.clinic.c46.booking.patient.application.service;

import com.clinic.c46.booking.patient.application.dto.CreatePatientInput;
import com.clinic.c46.booking.patient.application.port.in.PatientService;
import com.clinic.c46.booking.patient.domain.command.CreatePatientCommand;
import com.clinic.c46.booking.patient.domain.command.DeletePatientCommand;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PatientServiceImpl implements PatientService {

    private final CommandGateway commandGateway;

    @Override
    public String createPatient(CreatePatientInput input) {
        String patientId = UUID.randomUUID()
                .toString();

        commandGateway.sendAndWait(CreatePatientCommand.builder()
                .patientId(patientId)
                .name(input.name())
                .email(input.email())
                .phone(input.phone())
                .build());

        return patientId;
    }

    @Override
    public void deletePatient(String patientId) {
        commandGateway.sendAndWait(DeletePatientCommand.builder()
                .patientId(patientId)
                .build());
    }
}
