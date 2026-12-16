package com.hypecut.shared.error;

/** The request conflicts with the current state (e.g. duplicate). Mapped to HTTP 409 by {@link GlobalExceptionHandler}. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
