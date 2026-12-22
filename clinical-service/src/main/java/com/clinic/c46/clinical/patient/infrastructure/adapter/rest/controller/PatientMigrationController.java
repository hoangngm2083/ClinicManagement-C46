package com.clinic.c46.clinical.patient.infrastructure.adapter.rest.controller;

import com.clinic.c46.clinical.patient.application.dto.PatientInput;
import com.clinic.c46.clinical.patient.application.port.in.PatientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/migration")
public class PatientMigrationController {

    // Common email for all test patients
    private static final String TEST_EMAIL = "n21dccn034@student.ptithcm.edu.vn";

    private final PatientService patientService;

    @PostMapping("/patients/seed")
    public ResponseEntity<String> seedPatients() {
        patientService.register(new PatientInput("Nguyễn Văn A", TEST_EMAIL, "0123456789"));
        patientService.register(new PatientInput("Trần Thị B", TEST_EMAIL, "0987654321"));
        patientService.register(new PatientInput("Phạm Văn C", TEST_EMAIL, "0912345678"));
        patientService.register(new PatientInput("Lê Thị D", TEST_EMAIL, "0945678901"));
        patientService.register(new PatientInput("Hoàng Văn E", TEST_EMAIL, "0934567890"));
        return ResponseEntity.ok("Patients seeded successfully with email: " + TEST_EMAIL);
    }
}
