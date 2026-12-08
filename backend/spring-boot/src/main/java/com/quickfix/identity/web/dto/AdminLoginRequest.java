package com.quickfix.identity.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminLoginRequest(
        @NotBlank(message = "Email is required") @Email(message = "Valid email is required") String email,
        @NotBlank(message = "Password is required") @Size(min = 8, max = 128) String password,
        @NotBlank(message = "TOTP MFA code is required")
                @Pattern(regexp = "^\\d{6}$", message = "TOTP MFA code must be 6 digits")
                String totpCode) {}
