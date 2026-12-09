package com.quickfix.catalogue.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String slug,
        int displayOrder,
        boolean active,
        String iconKey,
        int version,
        String updatedByName,
        Instant updatedAt,
        long serviceCount,
        List<LocalisedLabelResponse> labels) {}
