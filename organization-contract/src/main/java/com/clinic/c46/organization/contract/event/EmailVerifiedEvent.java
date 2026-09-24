package com.clinic.c46.organization.contract.event;


import lombok.Builder;

@Builder
public record EmailVerifiedEvent(

        String verificationId, String email

) {
}
