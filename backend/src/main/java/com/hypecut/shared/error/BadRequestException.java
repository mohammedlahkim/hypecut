package com.hypecut.shared.error;

/** The client sent input that is well-formed JSON but semantically invalid. Mapped to HTTP 400 by {@link GlobalExceptionHandler}. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
