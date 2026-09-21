package com.clinic.c46.identity.contract.event;

import lombok.Builder;

@Builder
public record EmailVerificationFailedEvent(String verificationId, String email, String reason) {
}
