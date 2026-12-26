package com.dsaviz.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Size(max = 80, message = "display name must be at most 80 characters") String displayName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        @Size(max = 320)
        String email,

        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be between 8 and 72 characters")
        String password
) {
}
