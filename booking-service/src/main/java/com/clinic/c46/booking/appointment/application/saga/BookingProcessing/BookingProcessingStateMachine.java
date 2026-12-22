package com.clinic.c46.booking.appointment.application.saga.BookingProcessing;

public enum BookingProcessingStateMachine {
    LOCKED, PENDING_VERIFY_PATIENT_EMAIL, PENDING_RESOLVE_PATIENT, PENDING_CREATE_APPOINTMENT, PENDING_RELEASE_SLOT_LOCKED, COMPLETED, FAILED, TIMEOUT
}
