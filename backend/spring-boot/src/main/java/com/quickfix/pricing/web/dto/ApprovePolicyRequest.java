package com.quickfix.pricing.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApprovePolicyRequest(@NotBlank @Size(min = 3, max = 500) String approvalNote) {}
