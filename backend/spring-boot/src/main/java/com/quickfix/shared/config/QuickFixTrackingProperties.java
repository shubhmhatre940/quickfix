package com.quickfix.shared.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.tracking")
public record QuickFixTrackingProperties(
        @NotBlank(message = "TRACKING_TOKEN_SECRET must be set")
                @Size(min = 32, message = "TRACKING_TOKEN_SECRET must be at least 32 characters")
                String tokenSecret,
        @NotBlank(message = "TRACKING_BASE_URL must be set") String baseUrl,
        @Min(5) @Max(1440) int tokenTtlMinutes) {}
