package com.clinic.c46.clinical.infrastructure.adapter.persistence.jpa;

import com.clinic.c46.clinical.examination.application.port.out.PatientRepRepository;
import com.clinic.c46.clinical.workflow.application.port.out.PatientDirectory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReplicaPatientDirectory implements PatientDirectory {

    private final PatientRepRepository patients;

    @Override
    public boolean exists(String patientId) {
        return patients.existsById(patientId);
    }
}
