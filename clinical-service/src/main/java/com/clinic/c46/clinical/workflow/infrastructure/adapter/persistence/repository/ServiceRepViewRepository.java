package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.repository;

import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projection.ServiceRepView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ServiceRepViewRepository extends JpaRepository<ServiceRepView, String> {
}
