package com.clinic.c46.organization.auth.application.saga;

public enum EmailVerificationSagaStateMachine {
    PENDING_PATIENT_REPLY,
    TIMEOUT,
    COMPLETED,
    VALIDATE_OTP_FAILED,
}
