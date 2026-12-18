package com.hypecut.shared.error;

/** A feature that is not set up on this server (e.g. payments without keys). Mapped to HTTP 503. */
public class UnavailableException extends RuntimeException {

    public UnavailableException(String message) {
        super(message);
    }
}
