package com.clinic.c46.clinical.contract.event;

import lombok.Builder;

@Builder
public record ExaminationCompletedEvent(String examinationId, String status) {
}
