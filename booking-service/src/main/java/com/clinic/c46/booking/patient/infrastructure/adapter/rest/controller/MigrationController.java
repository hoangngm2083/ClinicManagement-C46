package com.clinic.c46.booking.patient.infrastructure.adapter.rest.controller;

import com.clinic.c46.booking.patient.application.dto.CreatePatientInput;
import com.clinic.c46.booking.patient.application.port.in.PatientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/migration")
public class MigrationController {

    private final PatientService patientService;

    // Common email for all test patients
    private static final String TEST_EMAIL = "n21dccn034@student.ptithcm.edu.vn";

    @PostMapping("/patients/seed")
    public ResponseEntity<String> seedPatients() {
        // Create test patients with common email
        patientService.createPatient(new CreatePatientInput("Nguyễn Văn A", TEST_EMAIL, "0123456789"));
        patientService.createPatient(new CreatePatientInput("Trần Thị B", TEST_EMAIL, "0987654321"));
        patientService.createPatient(new CreatePatientInput("Phạm Văn C", TEST_EMAIL, "0912345678"));
        patientService.createPatient(new CreatePatientInput("Lê Thị D", TEST_EMAIL, "0945678901"));
        patientService.createPatient(new CreatePatientInput("Hoàng Văn E", TEST_EMAIL, "0934567890"));

        return ResponseEntity.ok("Patients seeded successfully with email: " + TEST_EMAIL);
    }
}
