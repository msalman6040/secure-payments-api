package com.salman.payments.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** BCrypt only uses the first 72 bytes of a password, hence the maximum. */
public record RegisterRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 10, max = 72, message = "must be 10 to 72 characters") String password,
        @NotBlank @Size(max = 100) String fullName) {
}
