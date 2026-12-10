package com.quickfix.technician.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TechnicianAreaInput(@NotNull UUID serviceAreaId, @Min(1) int priority) {}
