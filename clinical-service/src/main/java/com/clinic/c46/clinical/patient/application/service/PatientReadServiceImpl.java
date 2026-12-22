package com.clinic.c46.clinical.patient.application.service;

import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import com.clinic.c46.clinical.patient.application.dto.PatientInfo;
import com.clinic.c46.clinical.patient.application.port.in.PatientReadService;
import com.clinic.c46.clinical.patient.application.port.out.PatientViewRepository;
import com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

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
    public List<PatientInfo> findAllActive() {
        return repository.findAll(specificationBuilder.<PatientView>notDeleted())
                .stream()
                .map(PatientReadServiceImpl::toInfo)
                .toList();
    }

    @Override
    public boolean isActive(String patientId) {
        return repository.findById(patientId)
                .filter(patient -> !patient.isDeleted())
                .isPresent();
    }

    private static PatientInfo toInfo(PatientView view) {
        return new PatientInfo(view.getId(), view.getName(), view.getEmail(), view.getPhone(), !view.isDeleted());
    }
}
