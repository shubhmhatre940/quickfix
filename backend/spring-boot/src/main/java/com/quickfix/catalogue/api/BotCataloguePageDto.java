package com.quickfix.catalogue.api;

import java.time.Instant;
import java.util.List;

public record BotCataloguePageDto(
        String requestedLanguage,
        int page,
        int size,
        long totalCategories,
        int totalPages,
        long cacheVersion,
        Instant generatedAt,
        List<BotCategoryDto> categories) {}
