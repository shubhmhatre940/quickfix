package com.quickfix.catalogue.api;

import java.util.UUID;

public record BotIssueDto(
        UUID id,
        String slug,
        int displayOrder,
        String label,
        String languageUsed,
        TranslationReviewStatus translationReviewStatus) {}
