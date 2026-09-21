package com.clinic.c46.booking.appointment.domain.exception;


public class LockedSlotNotFound extends RuntimeException {
    public LockedSlotNotFound(String message) {
        super(message);
    }

    public LockedSlotNotFound() {
        super("Locked Slot Not Found!");
    }
}
