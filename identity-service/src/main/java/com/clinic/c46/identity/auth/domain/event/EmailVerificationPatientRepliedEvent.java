package com.clinic.c46.identity.auth.domain.event;

import lombok.Builder;

@Builder
public record EmailVerificationPatientRepliedEvent(String verificationCode, String verificationId) {
}
