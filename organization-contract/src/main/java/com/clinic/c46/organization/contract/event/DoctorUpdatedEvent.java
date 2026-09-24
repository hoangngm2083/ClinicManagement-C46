package com.clinic.c46.organization.contract.event;

import lombok.Builder;

@Builder
public record DoctorUpdatedEvent(String doctorId, String doctorName, String eSignature) {
}
