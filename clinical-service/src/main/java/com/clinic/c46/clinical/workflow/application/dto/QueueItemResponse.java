package com.clinic.c46.clinical.workflow.application.dto;

import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import lombok.Builder;

import java.util.Optional;

@Builder
public record QueueItemResponse(String queueItemId,
                Optional<MedicalFormDetailsBase> medicalForm,
                Optional<ServiceRepDto> requestedService,
                QueueItemType type
) {
}
