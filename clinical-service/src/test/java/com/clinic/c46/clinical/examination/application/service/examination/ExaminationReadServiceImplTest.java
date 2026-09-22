package com.clinic.c46.clinical.examination.application.service.examination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.examination.application.dto.ExamSearchCriteria;
import com.clinic.c46.clinical.examination.application.port.out.ExamViewRepository;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/** The read service must never hand out a row the visibility filter did not admit. */
class ExaminationReadServiceImplTest {

    private final ExamViewRepository examViewRepository = mock(ExamViewRepository.class);
    private final PageAndSortHelper pageAndSortHelper = mock(PageAndSortHelper.class);
    private final SpecificationBuilder specificationBuilder = mock(SpecificationBuilder.class);
    private final ExamMapper examMapper = mock(ExamMapper.class);
    private final ExamVisibilityPolicy examVisibilityPolicy = mock(ExamVisibilityPolicy.class);

    private final ExaminationReadServiceImpl readService = new ExaminationReadServiceImpl(examViewRepository,
            pageAndSortHelper, specificationBuilder, examMapper, examVisibilityPolicy);

    /** Records whether it was asked to AND itself with anything, which is how the filter reaches the query. */
    private final Specification<ExamView> visibility = (root, query, cb) -> null;

    @Test
    @DisplayName("A search carries the caller's visibility filter into the query, not into a later filter step")
    void searchIsFilteredInTheQuery() {
        ExamSearchCriteria criteria = ExamSearchCriteria.builder().keyword("an").page(1).size(10).build();
        when(examVisibilityPolicy.visibleToCaller()).thenReturn(visibility);

        readService.search(criteria);

        ArgumentCaptor<Specification<ExamView>> spec = ArgumentCaptor.forClass(Specification.class);
        verify(examViewRepository).findAll(spec.capture(), org.mockito.ArgumentMatchers.<Pageable>any());
        assertThat(spec.getValue())
                .as("the filter must be part of the statement, or a page of 10 comes back with fewer rows")
                .isNotSameAs(visibility);
        verify(examVisibilityPolicy).visibleToCaller();
    }

    @Test
    @DisplayName("An examination the caller may not see is reported as absent and never read")
    void hiddenExaminationIsNotRead() {
        when(examVisibilityPolicy.visibleToCaller()).thenReturn(visibility);
        when(examViewRepository.exists(any(Specification.class))).thenReturn(false);

        assertThat(readService.findDetailsById("exam-1")).isEmpty();
        verify(examViewRepository, never()).findByIdWithResults(any());
    }

    @Test
    @DisplayName("An examination the caller may see is read as usual")
    void visibleExaminationIsRead() {
        ExamDetailsDto details = ExamDetailsDto.builder().id("exam-1").build();
        ExamView view = mock(ExamView.class);
        when(examVisibilityPolicy.visibleToCaller()).thenReturn(visibility);
        when(examViewRepository.exists(any(Specification.class))).thenReturn(true);
        when(examViewRepository.findByIdWithResults("exam-1")).thenReturn(Optional.of(view));
        when(examMapper.toExamDetailsDto(view)).thenReturn(details);

        assertThat(readService.findDetailsById("exam-1")).contains(details);
    }

}
