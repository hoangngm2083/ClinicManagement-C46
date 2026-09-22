package com.clinic.c46.clinical.contract.event;

import lombok.Builder;

/**
 * @param createdByStaffId the receptionist who opened the medical form this examination belongs to;
 *                         carried on the event because who is responsible for a record is part of
 *                         the record, and permission checks must not have to ask another service
 */
@Builder
public record ExaminationCreatedEvent(String examinationId, String patientId, String medicalFormId,
                                      String createdByStaffId) {

}
