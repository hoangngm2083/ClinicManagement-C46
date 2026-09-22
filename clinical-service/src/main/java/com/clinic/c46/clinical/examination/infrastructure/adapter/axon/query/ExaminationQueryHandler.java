package com.clinic.c46.clinical.examination.infrastructure.adapter.axon.query;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.query.GetExamDetailsByIdQuery;
import com.clinic.c46.clinical.examination.application.port.in.ExamDetailsLookup;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Answers the cross-context question about an examination.
 *
 * <p>The caller's identity does reach this handler now ({@code CallerAuthenticationInterceptor} rebuilds it from
 * the message), but it is not what decides the answer: this is the examination behind a piece of work the caller
 * already holds, not a browse. {@code ExaminationReadService} is the browse, and it filters by author.
 */
@Service
@RequiredArgsConstructor
public class ExaminationQueryHandler {

    private final ExamDetailsLookup examDetailsLookup;

    @QueryHandler
    public Optional<ExamDetailsDto> handle(GetExamDetailsByIdQuery query) {
        return examDetailsLookup.findDetailsById(query.examinationId());
    }
}
