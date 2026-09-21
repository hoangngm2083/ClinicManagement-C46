package com.clinic.c46.clinical.workflow.application.dto;


public record QueueItemDetailsDto(String queueItemId, String medicalFormId, String serviceId, String queueId,
                                  String staffId, String status) {
}
