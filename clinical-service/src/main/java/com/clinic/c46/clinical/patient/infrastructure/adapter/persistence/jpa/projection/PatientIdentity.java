package com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Which patient a name and phone number belong to. Written when registering, so it is never behind. */
@Entity
@Table(name = "patient_identity")
@Getter
@NoArgsConstructor
public class PatientIdentity {
    @Id
    @Column(name = "identity_key")
    private String identityKey;
    @Column(name = "patient_id", nullable = false)
    private String patientId;
}
