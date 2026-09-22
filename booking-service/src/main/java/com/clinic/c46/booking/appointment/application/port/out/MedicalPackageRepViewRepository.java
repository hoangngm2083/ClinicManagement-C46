package com.clinic.c46.booking.appointment.application.port.out;

import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.MedicalPackageRepView;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicalPackageRepViewRepository extends JpaRepository<MedicalPackageRepView, String> {
}
