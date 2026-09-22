package com.clinic.c46.booking.catalog.application.port.out;

import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.DepartmentViewRep;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentViewRepRepository extends JpaRepository<DepartmentViewRep, String> {
}
