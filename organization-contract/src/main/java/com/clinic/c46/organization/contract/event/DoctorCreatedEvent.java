package com.clinic.c46.organization.contract.event;

import lombok.Builder;

@Builder
public record DoctorCreatedEvent(String doctorId, String doctorName, String eSignature) {
}
