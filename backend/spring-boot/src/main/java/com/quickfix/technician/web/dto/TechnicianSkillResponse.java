package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.SkillLevel;
import java.time.Instant;
import java.util.UUID;

public record TechnicianSkillResponse(
        UUID id, UUID serviceId, String serviceName, SkillLevel skillLevel, boolean verified, Instant verifiedAt) {}
