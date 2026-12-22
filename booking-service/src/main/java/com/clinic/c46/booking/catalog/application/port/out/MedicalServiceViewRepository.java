package com.clinic.c46.booking.catalog.application.port.out;

import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalServiceView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MedicalServiceViewRepository extends JpaRepository<MedicalServiceView, String>, JpaSpecificationExecutor<MedicalServiceView> {

    boolean existsByDepartmentIdAndDeletedAtIsNull(String departmentId);
}
