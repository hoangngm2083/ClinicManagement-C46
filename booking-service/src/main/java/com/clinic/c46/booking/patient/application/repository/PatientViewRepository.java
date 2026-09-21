package com.clinic.c46.booking.patient.application.repository;


import com.clinic.c46.booking.patient.domain.view.PatientView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PatientViewRepository extends JpaRepository<PatientView, String>, JpaSpecificationExecutor<PatientView> {
}
