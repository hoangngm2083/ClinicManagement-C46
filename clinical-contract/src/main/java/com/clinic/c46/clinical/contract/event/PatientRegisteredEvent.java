package com.clinic.c46.clinical.contract.event;

/**
 * Clinical now holds this patient. For a booking, {@code patientId} differs from {@code bookedPatientId} when the
 * person was already known, and the booking must move to {@code patientId}. The booking fields are null otherwise.
 */
public record PatientRegisteredEvent(String patientId, String bookedPatientId, String bookingId,
                                     String appointmentId) {
}
