package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.SkillLevel;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TechnicianSkillInput(@NotNull UUID serviceId, @NotNull SkillLevel skillLevel) {}
