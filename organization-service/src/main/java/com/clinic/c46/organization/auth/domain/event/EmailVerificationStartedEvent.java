package com.clinic.c46.organization.auth.domain.event;


import lombok.Builder;

/**
 * Carries no OTP on purpose: the event store keeps this row forever, so the code lives in the verification
 * saga's state instead (see {@code EmailVerificationAggregate}).
 */
@Builder
public record EmailVerificationStartedEvent(String verificationId, String email) {
}
