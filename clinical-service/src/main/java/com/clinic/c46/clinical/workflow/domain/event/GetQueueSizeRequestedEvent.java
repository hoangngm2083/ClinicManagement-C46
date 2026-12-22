package com.clinic.c46.clinical.workflow.domain.event;

public record GetQueueSizeRequestedEvent(String staffId, String queueId) {
}
