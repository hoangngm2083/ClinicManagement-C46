package com.clinic.c46.clinical.workflow.domain.event;

import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import lombok.Builder;

@Builder
public record QueueItemTakenEvent(String queueItemId, String staffId, String queueId, QueueItemType type) {
}
