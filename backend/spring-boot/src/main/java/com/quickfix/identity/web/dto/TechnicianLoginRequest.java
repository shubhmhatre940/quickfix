package com.quickfix.identity.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TechnicianLoginRequest(
        @NotBlank(message = "Phone number is required")
                @Pattern(
                        regexp = "^\\+[1-9]\\d{7,14}$",
                        message = "Phone number must be in E.164 format (e.g. +919000000001)")
                String phoneE164,
        @NotBlank(message = "Password is required") @Size(min = 8, max = 128) String password) {}
