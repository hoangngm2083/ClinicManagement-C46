package com.clinic.c46.booking.appointment.domain.exception;

import com.clinic.c46.platform.starter.exception.BaseDomainException;

public class SlotUnavailableException extends BaseDomainException {
    public SlotUnavailableException() {
        this.message = "Slot unavailable!";
    }

    public SlotUnavailableException(String message) {
        this.message = message;
    }

}
