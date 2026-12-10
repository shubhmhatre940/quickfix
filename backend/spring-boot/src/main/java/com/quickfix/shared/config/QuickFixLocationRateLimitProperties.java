package com.quickfix.shared.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.location-rate-limit")
public record QuickFixLocationRateLimitProperties(
        @Min(1) @Max(1000) int maxRequests, @Min(1) @Max(3600) int windowSeconds) {}
