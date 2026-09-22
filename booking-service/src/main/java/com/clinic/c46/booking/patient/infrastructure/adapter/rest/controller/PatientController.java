package com.clinic.c46.booking.patient.infrastructure.adapter.rest.controller;

import com.clinic.c46.booking.patient.application.dto.CreatePatientInput;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import com.clinic.c46.booking.patient.application.port.in.PatientService;
import com.clinic.c46.booking.patient.infrastructure.adapter.rest.dto.CreatePatientRequest;
import com.clinic.c46.booking.patient.infrastructure.adapter.rest.dto.PatientResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/patient")
public class PatientController {

    private final PatientService patientService;
    private final PatientReadService patientReadService;

    @PostMapping
    public ResponseEntity<Map<String, String>> createPatient(@Valid @RequestBody CreatePatientRequest request) {
        String patientId = patientService.createPatient(
                new CreatePatientInput(request.name(), request.email(), request.phone()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("patientId", patientId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePatient(@PathVariable String id) {
        patientService.deletePatient(id);
        return ResponseEntity.noContent()
                .build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<PatientResponse> getPatientById(@PathVariable String id) {
        return patientReadService.findById(id)
                .map(PatientResponse::of)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound()
                        .build());
    }

    @GetMapping
    public ResponseEntity<List<PatientResponse>> getAllPatients() {
        return ResponseEntity.ok(patientReadService.findAllActive()
                .stream()
                .map(PatientResponse::of)
                .toList());
    }
}
