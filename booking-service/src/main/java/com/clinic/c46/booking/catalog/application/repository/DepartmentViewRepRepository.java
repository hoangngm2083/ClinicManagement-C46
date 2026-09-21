package com.clinic.c46.booking.catalog.application.repository;

import com.clinic.c46.booking.catalog.domain.view.DepartmentViewRep;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentViewRepRepository extends JpaRepository<DepartmentViewRep, String> {
}
