package com.quickfix.dispatch.web.dto;

import jakarta.validation.constraints.Size;

public record OfferDeclineRequest(@Size(max = 300) String reason) {}
