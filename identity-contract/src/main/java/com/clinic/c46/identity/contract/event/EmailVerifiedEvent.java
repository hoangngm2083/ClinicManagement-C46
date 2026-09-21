package com.clinic.c46.identity.contract.event;


import lombok.Builder;

@Builder
public record EmailVerifiedEvent(

        String verificationId, String email

) {
}
