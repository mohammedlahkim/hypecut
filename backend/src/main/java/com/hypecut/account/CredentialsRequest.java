package com.hypecut.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CredentialsRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 128, message = "must be 8 to 128 characters") String password) {

    /** Never print the password. */
    @Override
    public String toString() {
        return "CredentialsRequest[email=%s]".formatted(email);
    }
}
