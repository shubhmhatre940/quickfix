package com.quickfix.identity.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MfaConfirmRequest(
        @NotBlank(message = "TOTP code is required")
                @Pattern(regexp = "^\\d{6}$", message = "TOTP code must be 6 digits")
                String totpCode) {}
