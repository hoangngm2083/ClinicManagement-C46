package com.clinic.c46.clinical.examination.application.port.out;

import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.PatientRep;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepRepository extends JpaRepository<PatientRep, String> {
}
