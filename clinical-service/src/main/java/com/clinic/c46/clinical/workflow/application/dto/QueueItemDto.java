package com.clinic.c46.clinical.workflow.application.dto;

import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;

public record QueueItemDto(String queueItemId, String medicalFormId, String serviceId, QueueItemType type) {
}
