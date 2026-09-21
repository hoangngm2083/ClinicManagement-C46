package com.clinic.c46.clinical.workflow.application.event;

public record GetQueueSizeRequestedEvent(String staffId, String queueId) {
}
