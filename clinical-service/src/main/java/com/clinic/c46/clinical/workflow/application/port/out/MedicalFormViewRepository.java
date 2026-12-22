package com.clinic.c46.clinical.workflow.application.port.out;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.MedicalFormView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicalFormViewRepository extends JpaRepository<MedicalFormView, String>, JpaSpecificationExecutor<MedicalFormView> {
    boolean existsByServiceIdsContaining(String serviceId);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM medical_form WHERE :packageId = ANY(package_ids))", nativeQuery = true)
    boolean existsByPackageId(@Param("packageId") String packageId);

}
