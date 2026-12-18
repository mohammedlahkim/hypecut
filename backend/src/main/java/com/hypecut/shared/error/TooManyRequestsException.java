package com.hypecut.shared.error;

/** Too many attempts in a short time. Mapped to HTTP 429 by {@link GlobalExceptionHandler}. */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
