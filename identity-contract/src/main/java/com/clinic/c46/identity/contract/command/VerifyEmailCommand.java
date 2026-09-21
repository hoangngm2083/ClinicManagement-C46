package com.clinic.c46.identity.contract.command;

// TODO(step3): replace with policy on event


import lombok.Builder;

@Builder
public record VerifyEmailCommand(String verificationId, String email) {
}
