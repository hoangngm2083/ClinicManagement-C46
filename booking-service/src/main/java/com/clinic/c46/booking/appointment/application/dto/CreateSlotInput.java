package com.clinic.c46.booking.appointment.application.dto;

import java.time.LocalDate;

public record CreateSlotInput(int shift, LocalDate date, String medicalPackageId, int maxQuantity) {
}
