package com.clinic.c46.clinical.examination.domain.event;

import lombok.Builder;

@Builder
public record ExaminationDeletedEvent(String examId) {

}
