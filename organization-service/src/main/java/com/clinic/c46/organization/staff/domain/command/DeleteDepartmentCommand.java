package com.clinic.c46.organization.staff.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Builder
public record DeleteDepartmentCommand(@TargetAggregateIdentifier String departmentId) {

}
