package com.clinic.c46.platform.starter.exception;

public class ResourceExistedException extends RuntimeException {
    public ResourceExistedException(String message) {
        super(message + " đã tồn tại!");
    }
}
