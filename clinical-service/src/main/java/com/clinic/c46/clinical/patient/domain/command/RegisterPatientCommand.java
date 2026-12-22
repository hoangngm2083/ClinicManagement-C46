package com.clinic.c46.clinical.patient.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

/**
 * Creates the patient, or brings an existing record up to date; safe to send twice. The last three fields are only
 * echoed back to the booking that asked.
 */
@Builder
public record RegisterPatientCommand(@TargetAggregateIdentifier String patientId, String name, String phone,
                                     String email, String bookedPatientId, String bookingId,
                                     String appointmentId) {
}
