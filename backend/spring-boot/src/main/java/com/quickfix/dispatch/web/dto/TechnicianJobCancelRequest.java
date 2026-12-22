package com.quickfix.dispatch.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TechnicianJobCancelRequest(@NotBlank @Size(min = 5, max = 400) String reason) {}
