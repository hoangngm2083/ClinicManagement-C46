package com.clinic.c46.clinical.examination.application.port.out;

import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.DoctorRepView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DoctorRepViewRepository extends JpaRepository<DoctorRepView, String> {
}

