package com.clinic.c46.clinical.examination.domain.command;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Builder
public record CreateExaminationCommand(@TargetAggregateIdentifier @NotBlank String examinationId,
                                       @NotBlank String patientId,
                                       String medicalFormId,
                                       String createdByStaffId) {

}
