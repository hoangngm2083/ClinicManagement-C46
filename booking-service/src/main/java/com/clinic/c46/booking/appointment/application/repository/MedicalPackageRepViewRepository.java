package com.clinic.c46.booking.appointment.application.repository;

import com.clinic.c46.booking.appointment.domain.view.MedicalPackageRepView;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicalPackageRepViewRepository extends JpaRepository<MedicalPackageRepView, String> {
}
