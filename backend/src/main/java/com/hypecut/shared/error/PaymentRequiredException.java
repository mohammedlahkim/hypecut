package com.hypecut.shared.error;

/** The free tries are used up and there is no plan. Mapped to HTTP 402 by {@link GlobalExceptionHandler}. */
public class PaymentRequiredException extends RuntimeException {

    public PaymentRequiredException(String message) {
        super(message);
    }
}
