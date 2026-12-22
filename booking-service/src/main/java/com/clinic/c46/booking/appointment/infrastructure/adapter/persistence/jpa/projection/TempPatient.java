package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * A patient id held for a booking that clinical has not taken over yet. No name or contact details: only what is
 * needed to give the same person the same id.
 */
@Entity
@Table(name = "temp_patient", indexes = {@Index(columnList = "identity_key")})
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TempPatient {
    @Id
    @Column(name = "booking_id")
    private String bookingId;
    @Column(name = "identity_key", nullable = false)
    private String identityKey;
    @Column(name = "patient_id", nullable = false)
    private String patientId;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
