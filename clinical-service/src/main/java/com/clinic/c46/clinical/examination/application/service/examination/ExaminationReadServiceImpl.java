package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.examination.application.dto.ExamSearchCriteria;
import com.clinic.c46.clinical.examination.application.dto.ExamViewDto;
import com.clinic.c46.clinical.examination.application.dto.ExamsPagedDto;
import com.clinic.c46.clinical.examination.application.port.in.ExaminationReadService;
import com.clinic.c46.clinical.examination.application.port.out.ExamViewRepository;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SortDirection;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Examinations as a person is allowed to browse them.
 *
 * <p>{@code @PreAuthorize} sits here rather than on the controller so the rule holds for every caller of the port,
 * including one arriving over the query bus — {@code CallerAuthenticationInterceptor} puts the caller back on the
 * handler thread. The row filter goes into the query instead of discarding rows afterwards, otherwise a page of 10
 * would come back with however many rows survived.
 */
@Service
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ExaminationReadServiceImpl implements ExaminationReadService {

    private static final List<String> KEYWORD_FIELDS = List.of("patientName", "patientEmail");

    private final ExamViewRepository examViewRepository;
    private final PageAndSortHelper pageAndSortHelper;
    private final SpecificationBuilder specificationBuilder;
    private final ExamMapper examMapper;
    private final ExamVisibilityPolicy examVisibilityPolicy;

    @Override
    public ExamsPagedDto search(ExamSearchCriteria criteria) {
        Pageable pageable = pageAndSortHelper.buildPageable(criteria.page(), criteria.size(), "", SortDirection.ASC);

        Specification<ExamView> spec = Specification.<ExamView>allOf(
                        specificationBuilder.keyword(criteria.keyword(), KEYWORD_FIELDS))
                .and(examVisibilityPolicy.visibleToCaller());

        return pageAndSortHelper.toPaged(examViewRepository.findAll(spec, pageable),
                ExaminationReadServiceImpl::toViewDto, ExamsPagedDto::new);
    }

    @Override
    public Optional<ExamDetailsDto> findDetailsById(String examId) {
        Specification<ExamView> visible = Specification.<ExamView>allOf(
                        specificationBuilder.fieldEquals("id", examId))
                .and(examVisibilityPolicy.visibleToCaller());

        return examViewRepository.exists(visible)
                ? examViewRepository.findByIdWithResults(examId).map(examMapper::toExamDetailsDto)
                : Optional.empty();
    }

    private static ExamViewDto toViewDto(ExamView view) {
        return ExamViewDto.builder()
                .id(view.getId())
                .patientId(view.getPatientId())
                .patientName(view.getPatientName())
                .patientEmail(view.getPatientEmail())
                .medicalFormId(view.getMedicalFormId())
                .build();
    }
}
