package com.quickfix.catalogue.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ServiceResponse(
        UUID id,
        UUID categoryId,
        String categorySlug,
        String slug,
        int displayOrder,
        boolean active,
        String quotePolicy,
        String requiredSkill,
        boolean referencedByHistory,
        int version,
        String updatedByName,
        Instant updatedAt,
        List<LocalisedLabelResponse> labels,
        List<IssueTypeResponse> issues) {}
