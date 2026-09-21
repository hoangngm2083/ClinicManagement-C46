package com.clinic.c46.clinical.examination.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Builder
public record CompleteExaminationCommand(@TargetAggregateIdentifier String examinationId) {
}
