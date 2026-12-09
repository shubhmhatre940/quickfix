package com.quickfix.configpolicy.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApproveOperationalPolicyRequest(@NotBlank @Size(min = 3, max = 500) String approvalNote) {}
