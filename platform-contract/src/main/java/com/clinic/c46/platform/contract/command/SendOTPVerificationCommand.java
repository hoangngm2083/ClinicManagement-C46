package com.clinic.c46.platform.contract.command;

// TODO(step3): replace with policy on event

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Builder
public record SendOTPVerificationCommand(@TargetAggregateIdentifier String verificationId, String callbackUrl,
                                         String to,
                                         String verificationCode
) {
}
