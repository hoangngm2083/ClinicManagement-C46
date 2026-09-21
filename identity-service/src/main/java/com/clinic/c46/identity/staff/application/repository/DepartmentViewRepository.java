package com.clinic.c46.identity.staff.application.repository;

import com.clinic.c46.identity.staff.domain.view.DepartmentView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DepartmentViewRepository extends JpaRepository<DepartmentView, String>, JpaSpecificationExecutor<DepartmentView> {


}
