package com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Clinical's replica of booking's patient: only what examinations show and check. */
@Entity
@Table(name = "patient_rep")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class PatientRep {
    @Id
    private String id;
    private String name;
    private String email;
}
