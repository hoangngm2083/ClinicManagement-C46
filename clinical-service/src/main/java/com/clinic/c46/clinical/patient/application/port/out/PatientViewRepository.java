package com.clinic.c46.clinical.patient.application.port.out;

import com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PatientViewRepository extends JpaRepository<PatientView, String>, JpaSpecificationExecutor<PatientView> {
}
