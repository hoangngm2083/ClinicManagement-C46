package com.clinic.c46.clinical.patient.application.port.out;

import com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection.PatientIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface PatientIdentityRepository extends JpaRepository<PatientIdentity, String> {

    /** Keeps the first owner of a key, also when two registrations race. */
    @Modifying
    @Transactional
    @Query(value = "INSERT INTO patient_identity (identity_key, patient_id) VALUES (:key, :patientId) "
            + "ON CONFLICT (identity_key) DO NOTHING", nativeQuery = true)
    void claim(@Param("key") String key, @Param("patientId") String patientId);
}
