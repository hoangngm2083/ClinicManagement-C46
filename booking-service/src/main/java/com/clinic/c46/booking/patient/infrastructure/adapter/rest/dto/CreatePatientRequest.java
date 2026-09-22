package com.clinic.c46.booking.patient.infrastructure.adapter.rest.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreatePatientRequest(
        @NotBlank(message = "Tên bệnh nhân không được trống") @Size(max = 100) String name,

        @NotBlank(message = "Email không được trống") @Email @Size(max = 255) String email,

        @Pattern(regexp = "^\\+?[0-9\\s\\-()]{10,15}$", message = "Số điện thoại không hợp lệ") String phone) {
}
