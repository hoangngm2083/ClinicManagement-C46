package com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection;

import com.clinic.c46.platform.starter.persistence.BaseView;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "patient")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PatientView extends BaseView {
    @Id
    private String id;
    private String name;
    private String email;
    private String phone;
}
