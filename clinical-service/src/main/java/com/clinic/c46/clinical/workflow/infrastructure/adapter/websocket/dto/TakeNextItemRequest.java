package com.clinic.c46.clinical.workflow.infrastructure.adapter.websocket.dto;

import jakarta.validation.constraints.NotBlank;


public record TakeNextItemRequest(@NotBlank String queueId) {
}
