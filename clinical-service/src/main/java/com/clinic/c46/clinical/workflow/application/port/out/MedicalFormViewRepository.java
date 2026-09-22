package com.clinic.c46.clinical.workflow.application.port.out;

import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.MedicalFormView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicalFormViewRepository extends JpaRepository<MedicalFormView, String>, JpaSpecificationExecutor<MedicalFormView> {

}
