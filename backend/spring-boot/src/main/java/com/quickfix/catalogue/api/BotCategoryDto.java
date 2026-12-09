package com.quickfix.catalogue.api;

import java.util.List;
import java.util.UUID;

public record BotCategoryDto(
        UUID id,
        String slug,
        int displayOrder,
        String iconKey,
        String label,
        String languageUsed,
        TranslationReviewStatus translationReviewStatus,
        List<BotServiceDto> services) {}
