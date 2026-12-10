package com.quickfix.tracking.web.dto;

import com.quickfix.presence.api.LocationState;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LocationIssueRequest(@NotNull LocationState locationState, @Size(max = 250) String detail) {}
