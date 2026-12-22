package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.examination.application.port.in.PatientLookup;
import com.clinic.c46.clinical.examination.application.port.out.PatientRepRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PatientLookupImpl implements PatientLookup {

    private final PatientRepRepository patients;

    @Override
    public boolean exists(String patientId) {
        return patients.existsById(patientId);
    }
}
