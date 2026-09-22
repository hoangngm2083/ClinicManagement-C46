package com.clinic.c46.clinical.workflow.domain.event;

import lombok.Builder;

import java.util.Set;

/**
 * @param createdByStaffId the receptionist who opened this form; it travels on down to the
 *                         examination so a permission check is a column, not a lookup
 */
@Builder
public record MedicalFormCreatedEvent(String medicalFormId, String patientId, String invoiceId, String examinationId,
                                      Set<String> packageIds, String status, String createdByStaffId) {
}
