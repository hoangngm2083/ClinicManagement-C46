package com.clinic.c46.clinical.examination.application.port.in;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;

import java.util.Optional;

/**
 * The examination attached to a piece of work, fetched by id and not filtered by who is asking.
 *
 * <p>A different question from {@link ExaminationReadService}, not a different transport for the same one. There
 * the authority to see an examination comes from the row (a doctor sees what they wrote, a receptionist what they
 * opened); here it comes from already holding the thing that points at it — a queue item handed to this doctor, a
 * command telling platform to send this result. Filtering by author would hide a doctor's own queue item from them
 * until after they wrote the result.
 */
public interface ExamDetailsLookup {

    Optional<ExamDetailsDto> findDetailsById(String examId);

    boolean exists(String examId);
}
