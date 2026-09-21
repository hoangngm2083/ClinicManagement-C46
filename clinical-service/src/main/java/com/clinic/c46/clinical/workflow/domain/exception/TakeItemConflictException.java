package com.clinic.c46.clinical.workflow.domain.exception;

public class TakeItemConflictException extends IllegalStateException {
    public TakeItemConflictException(String message) {
        super(message);
    }
}
