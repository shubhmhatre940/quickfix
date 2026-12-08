package com.quickfix.shared.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.security")
public record QuickFixSecurityProperties(
        @NotBlank(message = "AUTH_ADMIN_TOKEN_SECRET must be set")
                @Size(min = 32, message = "AUTH_ADMIN_TOKEN_SECRET must be at least 32 characters")
                String adminTokenSecret,
        @NotBlank(message = "AUTH_TECH_TOKEN_SECRET must be set")
                @Size(min = 32, message = "AUTH_TECH_TOKEN_SECRET must be at least 32 characters")
                String technicianTokenSecret,
        @NotBlank(message = "PII_ENCRYPTION_KEY_BASE64 must be set") String totpEncryptionKeyBase64,
        boolean cookieSecure,
        @NotBlank @Pattern(regexp = "Strict|Lax|None", message = "cookieSameSite must be Strict, Lax, or None")
                String cookieSameSite) {}
