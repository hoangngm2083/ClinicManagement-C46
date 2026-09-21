package com.clinic.c46.platform.starter.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message + " không tồn tại!");
    }
}
