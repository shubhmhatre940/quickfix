package com.quickfix.tracking.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record LocationUpdateRequest(
        @NotNull Double latitude,
        @NotNull Double longitude,
        @NotNull Float accuracyM,
        @NotNull Instant recordedAt,
        @NotBlank @Size(max = 30) String source,
        UUID requestContextId) {}
