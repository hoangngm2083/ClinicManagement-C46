package com.clinic.c46.clinical.patient.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record DeletePatientCommand(@TargetAggregateIdentifier String patientId) {
}
