package com.quickfix.whatsapp.application;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

/**
 * Single source of truth for Meta WhatsApp Cloud API interactive message constraints,
 * pagination limits, conversation timeouts, and transactional outbox retry settings.
 */
@Validated
@ConfigurationProperties(prefix = "quickfix.whatsapp.menu-limits")
public record WhatsAppMenuLimitsProperties(
        @Min(1) int maxReplyButtons,
        @Min(3) int maxListRowsPerMessage,
        @Min(5) int maxButtonTitleLength,
        @Min(5) int maxListButtonTextLength,
        @Min(5) int maxListSectionTitleLength,
        @Min(5) int maxListRowTitleLength,
        @Min(10) int maxListRowDescriptionLength,
        @Min(60) int maxReplyButtonBodyLength,
        @Min(60) int maxListBodyLength,
        @Min(10) int maxReplyButtonIdLength,
        @Min(10) int maxListRowIdLength,
        @Min(1) int customerServiceWindowHours,
        @Min(1) int conversationTimeoutMinutes,
        @Min(1) int maxMediaItemsPerRequest,
        @Min(1) int outboxMaxAttempts,
        @Min(1) int outboxBaseBackoffSeconds) {

    @ConstructorBinding
    public WhatsAppMenuLimitsProperties {}

    /**
     * Convenience constructor defaulting Meta's documented interactive list button, section title,
     * body, and ID limits while allowing concise test instantiation.
     */
    public WhatsAppMenuLimitsProperties(
            int maxReplyButtons,
            int maxListRowsPerMessage,
            int maxButtonTitleLength,
            int maxListRowTitleLength,
            int maxListRowDescriptionLength,
            int customerServiceWindowHours,
            int conversationTimeoutMinutes,
            int maxMediaItemsPerRequest,
            int outboxMaxAttempts,
            int outboxBaseBackoffSeconds) {
        this(
                maxReplyButtons,
                maxListRowsPerMessage,
                maxButtonTitleLength,
                20,
                24,
                maxListRowTitleLength,
                maxListRowDescriptionLength,
                1024,
                4096,
                256,
                200,
                customerServiceWindowHours,
                conversationTimeoutMinutes,
                maxMediaItemsPerRequest,
                outboxMaxAttempts,
                outboxBaseBackoffSeconds);
    }
}
