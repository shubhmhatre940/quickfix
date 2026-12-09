package com.quickfix.catalogue.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IssueTypeResponse(
        UUID id,
        UUID serviceId,
        String slug,
        int displayOrder,
        boolean active,
        int version,
        String updatedByName,
        Instant updatedAt,
        List<LocalisedLabelResponse> labels) {}
