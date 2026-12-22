package com.clinic.c46.booking.patient.application.service;

import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import com.clinic.c46.booking.patient.application.port.out.PatientViewRepository;
import com.clinic.c46.booking.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/** The one place a patient row becomes a patient, so every question about a patient answers with all fields. */
@Service
@RequiredArgsConstructor
public class PatientReadServiceImpl implements PatientReadService {

    private final PatientViewRepository repository;
    private final SpecificationBuilder specificationBuilder;

    @Override
    public Optional<PatientInfo> findById(String patientId) {
        return repository.findById(patientId)
                .map(PatientReadServiceImpl::toInfo);
    }

    @Override
    public boolean exists(String patientId) {
        return repository.existsById(patientId);
    }

    @Override
    public List<PatientInfo> findAllActive() {
        return repository.findAll(specificationBuilder.<PatientView>notDeleted())
                .stream()
                .map(PatientReadServiceImpl::toInfo)
                .toList();
    }

    private static PatientInfo toInfo(PatientView view) {
        return new PatientInfo(view.getId(), view.getName(), view.getEmail(), view.getPhone());
    }
}
