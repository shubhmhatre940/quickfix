package com.quickfix.admin.web.dto;

import java.util.UUID;

public record SeededPilotTechnicianDto(
        UUID technicianId,
        String displayName,
        String phoneMasked,
        String preferredLanguage,
        double latitude,
        double longitude,
        int verifiedSkillsCount,
        String status) {}
