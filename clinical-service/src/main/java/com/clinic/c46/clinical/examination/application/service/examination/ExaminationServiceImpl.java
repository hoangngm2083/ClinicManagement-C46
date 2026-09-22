package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.examination.application.port.in.ExaminationService;
import com.clinic.c46.clinical.examination.domain.command.AddResultCommand;
import com.clinic.c46.clinical.examination.application.port.in.ExamDetailsLookup;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.examination.application.port.out.MedicalServiceCatalog;
import com.clinic.c46.clinical.examination.application.port.out.StaffDirectory;
import com.clinic.c46.clinical.examination.application.service.examination.dto.ExamResultDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExaminationServiceImpl implements ExaminationService {

    private final CommandGateway commandGateway;
    private final StaffDirectory staffDirectory;
    private final MedicalServiceCatalog medicalServiceCatalog;
    private final ExamDetailsLookup examDetailsLookup;

    @Override
    public CompletableFuture<Void> createResult(String staffId, ExamResultDto examResultDto) {
        log.info("[ExaminationService] Creating result for examId: {}, staffId: {}", examResultDto.examId(), staffId);

        // Local read model first and synchronously: it costs one statement, and failing here saves two round trips.
        if (!examDetailsLookup.exists(examResultDto.examId())) {
            log.warn("[ExaminationService] Examination not found: {}", examResultDto.examId());
            throw new ResourceNotFoundException("Hồ sơ khám");
        }

        // The two cross-context checks do leave the process, so they run side by side.
        CompletableFuture<Void> staffValidation = validateStaffExists(staffId);
        CompletableFuture<Void> serviceValidation = validateServiceExists(examResultDto.serviceId());

        return CompletableFuture.allOf(staffValidation, serviceValidation)
                .thenCompose(v -> {
                    AddResultCommand cmd = new AddResultCommand(examResultDto.examId(), examResultDto.doctorId(),
                            examResultDto.serviceId(), examResultDto.data());
                    return commandGateway.send(cmd);
                });
    }

    private CompletableFuture<Void> validateStaffExists(String staffId) {
        return staffDirectory.exists(staffId).thenAccept(exists -> {
            if (Boolean.FALSE.equals(exists)) {
                log.warn("[ExaminationService] Staff not found: {}", staffId);
                throw new ResourceNotFoundException("Nhân viên không tồn tại");
            }
        });
    }

    private CompletableFuture<Void> validateServiceExists(String serviceId) {
        return medicalServiceCatalog.exists(serviceId).thenAccept(exists -> {
            if (Boolean.FALSE.equals(exists)) {
                log.warn("[ExaminationService] Service not found: {}", serviceId);
                throw new ResourceNotFoundException("Dịch vụ không tồn tại");
            }
        });
    }
}
