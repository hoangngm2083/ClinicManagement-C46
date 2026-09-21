package com.clinic.c46.clinical.workflow.infrastructure.adapter.websocket.dto;

import lombok.Builder;

import java.util.Set;

@Builder
public record RequestAdditionalServicesRequest(String queueItemId, Set<String> additionalServiceIds) {
}
