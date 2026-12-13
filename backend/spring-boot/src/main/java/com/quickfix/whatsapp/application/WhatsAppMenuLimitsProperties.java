package com.quickfix.whatsapp.application;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Single source of truth for Meta WhatsApp interactive message constraints,
 * pagination limits, conversation timeouts, and transactional outbox retry settings.
 */
@Validated
@ConfigurationProperties(prefix = "quickfix.whatsapp.menu-limits")
public record WhatsAppMenuLimitsProperties(
        @Min(1) int maxReplyButtons,
        @Min(3) int maxListRowsPerMessage,
        @Min(5) int maxButtonTitleLength,
        @Min(5) int maxListRowTitleLength,
        @Min(10) int maxListRowDescriptionLength,
        @Min(1) int customerServiceWindowHours,
        @Min(1) int conversationTimeoutMinutes,
        @Min(1) int maxMediaItemsPerRequest,
        @Min(1) int outboxMaxAttempts,
        @Min(1) int outboxBaseBackoffSeconds) {}
