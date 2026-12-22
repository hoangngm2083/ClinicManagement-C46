package com.clinic.c46.clinical.patient.infrastructure.adapter.rest.controller;

import com.clinic.c46.clinical.patient.application.dto.PatientInput;
import com.clinic.c46.clinical.patient.application.port.in.PatientReadService;
import com.clinic.c46.clinical.patient.application.port.in.PatientService;
import com.clinic.c46.clinical.patient.infrastructure.adapter.rest.dto.CreatePatientRequest;
import com.clinic.c46.clinical.patient.infrastructure.adapter.rest.dto.PatientResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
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
        String patientId = patientService.register(
                new PatientInput(request.name(), request.email(), request.phone()));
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
