package com.quickfix.technician.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifySkillRequest(boolean verified, @NotBlank @Size(min = 3, max = 500) String reason) {}
