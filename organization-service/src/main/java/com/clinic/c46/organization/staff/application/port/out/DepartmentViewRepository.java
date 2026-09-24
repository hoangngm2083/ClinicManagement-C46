package com.clinic.c46.organization.staff.application.port.out;

import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.DepartmentView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DepartmentViewRepository extends JpaRepository<DepartmentView, String>, JpaSpecificationExecutor<DepartmentView> {


}
