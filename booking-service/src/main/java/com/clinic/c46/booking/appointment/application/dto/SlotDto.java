package com.clinic.c46.booking.appointment.application.dto;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlotDto {
    private String slotId;
    private String medicalPackageId;
    private LocalDate date;
    private int shift;
    private int maxQuantity;
    private int remainingQuantity;
}




