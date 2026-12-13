package com.quickfix.shared.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.webhook-rate-limit")
public record QuickFixWebhookRateLimitProperties(@Min(1) int maxRequests, @Min(1) int windowSeconds) {}
