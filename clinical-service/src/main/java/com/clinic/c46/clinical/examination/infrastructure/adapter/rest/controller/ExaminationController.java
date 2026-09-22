package com.clinic.c46.clinical.examination.infrastructure.adapter.rest.controller;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.examination.application.dto.ExamSearchCriteria;
import com.clinic.c46.clinical.examination.application.dto.ExamsPagedDto;
import com.clinic.c46.clinical.examination.application.port.in.ExaminationReadService;
import com.clinic.c46.clinical.examination.application.port.in.ExaminationService;
import com.clinic.c46.clinical.examination.application.service.examination.dto.ExamResultDto;
import com.clinic.c46.clinical.examination.infrastructure.adapter.rest.dto.CreateResultRequest;
import com.clinic.c46.platform.starter.security.CallerContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/examination")
@RequiredArgsConstructor
@Validated
@Slf4j
public class ExaminationController {

    private final ExaminationReadService examinationReadService;
    private final ExaminationService examinationService;
    private final CallerContext callerContext;

    @GetMapping
    public ResponseEntity<ExamsPagedDto> searchExaminations(@RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size) {

        ExamSearchCriteria criteria = ExamSearchCriteria.builder()
                .keyword(keyword)
                .page(page)
                .size(size)
                .build();

        return ResponseEntity.ok(examinationReadService.search(criteria));
    }

    @GetMapping("/{examId}")
    public ResponseEntity<ExamDetailsDto> getExaminationById(@PathVariable String examId) {
        return examinationReadService.findDetailsById(examId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound()
                        .build());
    }

    @PostMapping("/{examId}/result")
    public CompletableFuture<ResponseEntity<Void>> createResult(
            @PathVariable @NotBlank(message = "Mã hồ sơ không được trống") String examId,
            @Valid @RequestBody CreateResultRequest request) {

        // The author is the verified caller, never a request header: the gateway only strips its own
        // X-Auth-* headers, so anything else the client sends can name any doctor it likes.
        String staffId = callerContext.require()
                .staffId();

        log.info("[ExaminationController] Received create result request from staffId: {}, examId: {}", staffId,
                examId);

        ExamResultDto examResultDto = ExamResultDto.builder()
                .examId(examId)
                .doctorId(staffId)
                .serviceId(request.serviceId())
                .data(request.data())
                .build();

        return examinationService.createResult(staffId, examResultDto)
                .thenApply(result -> ResponseEntity.created(URI.create("/api/examination/" + examId + "/result"))
                        .build());
    }

}
