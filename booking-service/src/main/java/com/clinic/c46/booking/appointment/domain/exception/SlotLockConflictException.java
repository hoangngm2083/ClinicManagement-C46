package com.clinic.c46.booking.appointment.domain.exception;

import com.clinic.c46.platform.starter.exception.BaseDomainException;

public class SlotLockConflictException extends BaseDomainException {

    public SlotLockConflictException(){
        this.message = "Slot lock conflict!";
    }
    public SlotLockConflictException(String message) {
       this.message = message;
    }
}
