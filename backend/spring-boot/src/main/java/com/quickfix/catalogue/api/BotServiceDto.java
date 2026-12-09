package com.quickfix.catalogue.api;

import java.util.List;
import java.util.UUID;

public record BotServiceDto(
        UUID id,
        UUID categoryId,
        String slug,
        int displayOrder,
        String label,
        String languageUsed,
        TranslationReviewStatus translationReviewStatus,
        String quotePolicy,
        String requiredSkill,
        List<BotIssueDto> issues) {}
