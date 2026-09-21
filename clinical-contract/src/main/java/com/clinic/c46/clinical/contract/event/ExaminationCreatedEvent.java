package com.clinic.c46.clinical.contract.event;

import lombok.Builder;

@Builder
public record ExaminationCreatedEvent(String examinationId, String patientId, String medicalFormId) {

}
