package com.clinic.c46.organization.auth.domain.event;


import lombok.Builder;

@Builder
public record EmailVerificationStartedEvent(String verificationId, String email, String code) {
}
