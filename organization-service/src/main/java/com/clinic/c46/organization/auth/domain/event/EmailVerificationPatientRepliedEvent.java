package com.clinic.c46.organization.auth.domain.event;

import lombok.Builder;

/**
 * Known gap: {@code verificationCode} is what the visitor submitted, so a correct reply puts a valid OTP in the
 * event store. An Axon saga can only be driven by an event, and this one is what wakes
 * {@code EmailVerificationProcessingSaga} up, so removing the field means changing how the reply reaches the
 * saga. Bounded for now by the code being usable for five minutes only.
 */
@Builder
public record EmailVerificationPatientRepliedEvent(String verificationCode, String verificationId) {
}
