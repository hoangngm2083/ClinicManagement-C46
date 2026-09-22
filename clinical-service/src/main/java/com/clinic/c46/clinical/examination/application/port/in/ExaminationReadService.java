package com.clinic.c46.clinical.examination.application.port.in;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.examination.application.dto.ExamSearchCriteria;
import com.clinic.c46.clinical.examination.application.dto.ExamsPagedDto;

import java.util.Optional;

/**
 * Examinations as an end user is allowed to see them: every method narrows the result to what the
 * current caller may read.
 *
 * <p>A query handler may go through this port: {@code CallerAuthenticationInterceptor} rebuilds the caller on the
 * handler thread, so the filter still knows whom to filter by. What must not come through here is a fetch of one
 * examination that a caller already has the right to work on — that is {@link ExamDetailsLookup}.
 */
public interface ExaminationReadService {

    ExamsPagedDto search(ExamSearchCriteria criteria);

    /**
     * @return empty both when no such examination exists and when the caller may not see it —
     *         telling the two apart would leak which ids exist
     */
    Optional<ExamDetailsDto> findDetailsById(String examId);
}
