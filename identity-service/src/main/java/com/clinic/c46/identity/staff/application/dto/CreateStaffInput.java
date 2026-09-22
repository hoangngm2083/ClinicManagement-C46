package com.clinic.c46.identity.staff.application.dto;

public record CreateStaffInput(
        String name,
        String email,
        String phone,
        String description,
        String image,
        int role,
        String eSignature,
        String departmentId,
        String password) {
}
