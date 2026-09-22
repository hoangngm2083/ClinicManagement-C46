package com.clinic.c46.clinical.workflow.infrastructure.adapter.rest.controller;


import com.clinic.c46.clinical.workflow.application.service.medicalForm.dto.CreateMedicalFormDto;
import com.clinic.c46.clinical.workflow.application.port.in.MedicalFormService;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.rest.dto.CreateMedicalFormRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Validated
@RestController
@RequestMapping("/medical-form")
@RequiredArgsConstructor
public class MedicalFormController {

    private final MedicalFormService medicalFormService;

    @PostMapping
    public CompletableFuture<ResponseEntity<Map<String, String>>> createMedicalForm(
            @RequestBody @Valid CreateMedicalFormRequest request) {
        return medicalFormService.createMedicalForm(new CreateMedicalFormDto(request.patientId(), request.medicalPackageIds()))
                .thenApply(id -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(Map.of("medicalFormId", id)));

    }

    @GetMapping
    public CompletableFuture<ResponseEntity<String>> getAllMedicalForms(
            @RequestBody @Valid CreateMedicalFormRequest request) {
        return medicalFormService.createMedicalForm(new CreateMedicalFormDto(request.patientId(), request.medicalPackageIds()))
                .thenApply(response -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(response));
    }

}
