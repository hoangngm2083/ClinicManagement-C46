package com.clinic.c46.platform.starter.exception;

public class TransientDataNotReadyException extends RuntimeException {
    public TransientDataNotReadyException(String message) {
        super(message);
    }
}
