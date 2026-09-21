package com.clinic.c46.clinical.contract.query;

import lombok.Builder;

@Builder
public record GetExamDetailsByIdQuery(String examinationId) {
}
