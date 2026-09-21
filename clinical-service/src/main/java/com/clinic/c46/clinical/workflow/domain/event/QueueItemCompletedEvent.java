package com.clinic.c46.clinical.workflow.domain.event;

public record QueueItemCompletedEvent(String queueItemId, String staffId, String serviceId) {
}
