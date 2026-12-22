package com.clinic.c46.booking.appointment.application.port.out;

import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.TempPatient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

public interface TempPatientRepository extends JpaRepository<TempPatient, String> {
    Optional<TempPatient> findFirstByIdentityKey(String identityKey);

    @Modifying
    @Transactional
    @Query("delete from TempPatient t where t.createdAt < :limit")
    int deleteOlderThan(@Param("limit") LocalDateTime limit);
}
