package com.clinic.c46.clinical.examination.infrastructure.adapter.axon.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.query.GetExamDetailsByIdQuery;
import com.clinic.c46.clinical.examination.application.port.in.ExamDetailsLookup;
import com.clinic.c46.clinical.examination.application.port.in.ExaminationReadService;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The cross-context query must not be answered through the browse path.
 *
 * <p>Platform asks for the examination a command told it to email about; {@code ExaminationReadService} answers
 * "the examinations you wrote a result on". Route this through that and platform silently stops sending result
 * emails, and a doctor stops seeing their own queue item until after they write the result - failures no other
 * test sees.
 */
class ExaminationQueryHandlerTest {

    @Test
    @DisplayName("The query handler answers from the by-id lookup, not from the author-filtered read service")
    void answersFromTheUnauthorizedLookup() {
        ExamDetailsLookup lookup = mock(ExamDetailsLookup.class);
        ExamDetailsDto exam = ExamDetailsDto.builder().id("exam-1").patientEmail("a@example.com").build();
        when(lookup.findDetailsById("exam-1")).thenReturn(Optional.of(exam));

        Optional<ExamDetailsDto> answer = new ExaminationQueryHandler(lookup)
                .handle(new GetExamDetailsByIdQuery("exam-1"));

        assertThat(answer).contains(exam);
    }

    @Test
    @DisplayName("The query handler does not depend on the authorized read service at all")
    void doesNotDependOnTheAuthorizedReadService() {
        boolean dependsOnReadService = Arrays.stream(ExaminationQueryHandler.class.getDeclaredFields())
                .map(Field::getType)
                .anyMatch(ExaminationReadService.class::equals);
        assertThat(dependsOnReadService)
                .as("the author filter here would hide the examination from the very person working on it")
                .isFalse();
    }
}
