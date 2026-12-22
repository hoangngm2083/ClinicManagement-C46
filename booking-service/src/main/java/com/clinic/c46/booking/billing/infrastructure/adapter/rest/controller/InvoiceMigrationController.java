package com.clinic.c46.booking.billing.infrastructure.adapter.rest.controller;

import com.clinic.c46.booking.billing.domain.command.IssueInvoiceCommand;
import com.clinic.c46.clinical.contract.dto.MedicalFormDto;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.contract.query.GetAllMedicalFormsQuery;
import com.clinic.c46.clinical.contract.query.GetMedicalFormByIdQuery;
import com.clinic.c46.booking.billing.application.service.PackageSnapshots;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Dev seeder. Off in production: it issues invoices for medical forms that may still have a live workflow saga,
 * and {@code InvoiceCreatedEvent} is what pushes that saga on to the next step.
 */
@Profile("!prod")
@RestController
@RequestMapping("/migration/invoice")
@RequiredArgsConstructor
@Slf4j
public class InvoiceMigrationController {

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;
    private final PackageSnapshots packageSnapshots;

    /**
     * Migrate invoice for a specific medical form
     * Query để lấy medicalForm từ DB, sau đó tạo invoice
     */
    @PostMapping("/migrate/{medicalFormId}")
    public CompletableFuture<ResponseEntity<Map<String, String>>> migrateInvoiceByMedicalForm(
            @PathVariable String medicalFormId) {
        log.info("Starting invoice migration for medicalFormId: {}", medicalFormId);

        // Step 1: Query để lấy medicalForm từ QueryGateway
        return queryGateway.query(new GetMedicalFormByIdQuery(medicalFormId),
                        ResponseTypes.optionalInstanceOf(MedicalFormDto.class))
                .thenApply(result -> result.orElseThrow(
                        () -> new ResourceNotFoundException("Phiếu khám bệnh")))
                // Step 2: Create invoice command và gửi qua CommandGateway
                .thenCompose(medicalFormDto -> {
                    log.info("Medical form found. Creating invoice for patient: {}", medicalFormDto.patientId());

                    // The form's own invoiceId, so a re-run is a no-op instead of a second invoice.
                    String invoiceId = medicalFormDto.invoiceId();
                    
                    IssueInvoiceCommand command = IssueInvoiceCommand.builder()
                            .invoiceId(invoiceId)
                            .medicalFormId(medicalFormId)
                            .patientId(medicalFormDto.patientId())
                            .packages(packageSnapshots.of(medicalFormDto.packageIds()))
                            .build();

                    return commandGateway.send(command)
                            .thenApply(resp -> {
                                Map<String, String> response = new HashMap<>();
                                response.put("invoiceId", invoiceId);
                                response.put("medicalFormId", medicalFormId);
                                response.put("patientId", medicalFormDto.patientId());
                                response.put("status", "CREATED");
                                return ResponseEntity.status(HttpStatus.CREATED).body(response);
                            });
                });
    }

    /**
     * Migrate invoices for all medical forms in database
     * Step 1: Query QueryGateway để lấy tất cả medicalFormIds từ DB
     * Step 2: Migrate invoices dựa trên medicalFormIds nhận được
     */
    @PostMapping("/batch")
    public CompletableFuture<ResponseEntity<Map<String, Object>>> migrateInvoicesBatch() {
        log.info("Starting batch invoice migration - querying all medical forms from database");

        // Step 1: Query tất cả medical forms từ DB qua QueryGateway
        return queryGateway.query(new GetAllMedicalFormsQuery(),
                ResponseTypes.multipleInstancesOf(MedicalFormDto.class))
                .thenCompose(medicalForms -> {
                    log.info("Found {} medical forms in database. Starting migration...", medicalForms.size());

                    if (medicalForms.isEmpty()) {
                        log.warn("No medical forms found in database");
                        Map<String, Object> response = new HashMap<>();
                        response.put("totalMedicalForms", 0);
                        response.put("totalMigrated", 0);
                        response.put("migrationResults", Collections.emptyList());
                        response.put("status", "NO_MEDICAL_FORMS");
                        return CompletableFuture.completedFuture(ResponseEntity.ok(response));
                    }

                    // One form that cannot be billed must not stop the others.
                    List<CompletableFuture<Map<String, String>>> migrationFutures = medicalForms.stream()
                            .map(this::migrateOne)
                            .collect(Collectors.toList());

                    return CompletableFuture.allOf(migrationFutures.toArray(new CompletableFuture[0]))
                            .thenApply(v -> {
                                List<Map<String, String>> results = migrationFutures.stream()
                                        .map(CompletableFuture::join)
                                        .collect(Collectors.toList());

                                Map<String, Object> response = new HashMap<>();
                                response.put("totalMedicalForms", medicalForms.size());
                                long failed = results.stream().filter(r -> "FAILED".equals(r.get("status"))).count();
                                response.put("totalMigrated", results.size() - failed);
                                response.put("totalFailed", failed);
                                response.put("migrationResults", results);
                                response.put("status", "BATCH_MIGRATION_COMPLETED");

                                log.info("Batch migration completed. Total migrated: {}/{}", results.size() - failed, medicalForms.size());
                                return ResponseEntity.status(HttpStatus.CREATED).body(response);
                            });
                })
                .exceptionally(ex -> {
                    log.error("Error during batch migration", ex);
                    Map<String, Object> errorResponse = new HashMap<>();
                    errorResponse.put("error", ex.getMessage());
                    errorResponse.put("status", "MIGRATION_FAILED");
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
                });
    }

    private CompletableFuture<Map<String, String>> migrateOne(MedicalFormDto medicalForm) {
        Map<String, String> result = new HashMap<>();
        result.put("invoiceId", medicalForm.invoiceId());
        result.put("medicalFormId", medicalForm.id());
        result.put("patientId", medicalForm.patientId());

        return CompletableFuture.completedFuture(medicalForm)
                .thenCompose(form -> commandGateway.send(IssueInvoiceCommand.builder()
                        .invoiceId(form.invoiceId())
                        .medicalFormId(form.id())
                        .patientId(form.patientId())
                        .packages(packageSnapshots.of(form.packageIds()))
                        .build()))
                .handle((response, error) -> {
                    if (error == null) {
                        result.put("status", "CREATED");
                        return result;
                    }
                    log.warn("Invoice migration failed for medicalFormId={}", medicalForm.id(), error);
                    result.put("status", "FAILED");
                    result.put("error", String.valueOf(error.getMessage()));
                    return result;
                });
    }
}
