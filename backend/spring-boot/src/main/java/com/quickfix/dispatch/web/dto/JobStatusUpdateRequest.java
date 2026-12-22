package com.quickfix.dispatch.web.dto;

import com.quickfix.booking.api.BookingStatus;
import jakarta.validation.constraints.NotNull;

public record JobStatusUpdateRequest(@NotNull BookingStatus status) {}
