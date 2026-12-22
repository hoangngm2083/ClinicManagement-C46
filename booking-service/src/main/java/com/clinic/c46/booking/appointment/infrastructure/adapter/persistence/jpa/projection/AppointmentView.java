package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection;

import com.clinic.c46.platform.starter.persistence.BaseView;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "appointment")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class AppointmentView extends BaseView {
    @Id
    private String id;
    private int shift;
    private LocalDate date;
    private String patientName;
    private String patientEmail;
    private String patientId;
    private String state;
    private boolean isReminded;
    
    // Snapshot price and priceVersion at booking time
    private BigDecimal snapshotPrice;
    private int snapshotPriceVersion;

    // Catalog owns the package; only its id is stored here.
    @Column(name = "medical_package_id")
    private String medicalPackageId;
}

