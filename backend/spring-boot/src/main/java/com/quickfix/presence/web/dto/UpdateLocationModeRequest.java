package com.quickfix.presence.web.dto;

import com.quickfix.presence.api.LocationMode;
import jakarta.validation.constraints.NotNull;

public record UpdateLocationModeRequest(@NotNull LocationMode locationMode) {}
