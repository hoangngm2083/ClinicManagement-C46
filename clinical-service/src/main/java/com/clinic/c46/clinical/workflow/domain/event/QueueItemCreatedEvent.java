package com.clinic.c46.clinical.workflow.domain.event;

import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import lombok.Builder;

@Builder
public record QueueItemCreatedEvent(String queueItemId,
        String medicalFormId,
        String serviceId,
        String queueId,
        String status,
        QueueItemType type) {
}
