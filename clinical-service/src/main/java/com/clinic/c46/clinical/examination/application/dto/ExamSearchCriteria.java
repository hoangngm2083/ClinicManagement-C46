package com.clinic.c46.clinical.examination.application.dto;

import lombok.Builder;

/**
 * What the caller asked for. Who is asking is deliberately not in here: the read service asks
 * {@code CallerContext}, so no caller can widen their own visibility by sending a different body.
 */
@Builder
public record ExamSearchCriteria(String keyword, Integer page, Integer size) {
}
