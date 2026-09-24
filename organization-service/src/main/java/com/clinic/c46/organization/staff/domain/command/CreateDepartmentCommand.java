package com.clinic.c46.organization.staff.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Builder
public record CreateDepartmentCommand(@TargetAggregateIdentifier String departmentId, String name, String description

) {

}
