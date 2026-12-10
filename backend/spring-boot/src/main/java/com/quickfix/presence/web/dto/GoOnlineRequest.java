package com.quickfix.presence.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record GoOnlineRequest(
        @NotNull Double latitude,
        @NotNull Double longitude,
        @NotNull Float accuracyM,
        @NotNull Instant recordedAt,
        @NotBlank @Size(max = 30) String source) {}
