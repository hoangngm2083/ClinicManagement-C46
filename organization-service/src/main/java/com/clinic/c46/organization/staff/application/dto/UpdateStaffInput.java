package com.clinic.c46.organization.staff.application.dto;

public record UpdateStaffInput(
        String name,
        String phone,
        String description,
        String image,
        int role,
        String eSignature,
        String departmentId) {
}
