package com.clinic.c46.clinical.workflow.domain.event;

import lombok.Builder;

@Builder
public record MedicalFormCompletedEvent(
        String medicalFormId,
        String status) {
}
