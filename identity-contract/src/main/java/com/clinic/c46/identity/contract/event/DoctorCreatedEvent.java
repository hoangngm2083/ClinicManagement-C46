package com.clinic.c46.identity.contract.event;

import lombok.Builder;

@Builder
public record DoctorCreatedEvent(String doctorId, String doctorName, String eSignature) {
}
