package com.clinic.c46.ExaminationFlowService.domain.event;

import lombok.Builder;

/**
 * The examination workflow for a medical form cannot continue.
 *
 * <p>Makes failure OBSERVABLE: without it a stuck workflow is silent - reception never finds out
 * and the patient keeps waiting. Consumed by projections, WebSocket notifications and alerting.
 */
@Builder
public record ClinicWorkFlowFailedEvent(String medicalFormId, String patientId, String stage, String reason) {
}
