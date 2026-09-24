package com.clinic.c46.organization.auth.domain.event;

import lombok.Builder;

@Builder
public record EmailVerificationPatientRepliedEvent(String verificationCode, String verificationId) {
}
