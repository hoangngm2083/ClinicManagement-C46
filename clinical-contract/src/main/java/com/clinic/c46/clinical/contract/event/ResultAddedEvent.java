package com.clinic.c46.clinical.contract.event;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;

@Builder
public record ResultAddedEvent(String examinationId, String doctorId, String serviceId, JsonNode data) {

}
