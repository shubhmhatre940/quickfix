package com.quickfix.catalogue.web.dto;

import com.quickfix.catalogue.api.TranslationReviewStatus;
import java.time.Instant;
import java.util.UUID;

public record LocalisedLabelResponse(
        UUID id,
        String languageCode,
        String labelText,
        String description,
        TranslationReviewStatus translationReviewStatus,
        String reviewedByName,
        Instant reviewedAt,
        Instant updatedAt) {}
