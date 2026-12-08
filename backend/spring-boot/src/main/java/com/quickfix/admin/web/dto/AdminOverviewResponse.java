package com.quickfix.admin.web.dto;

import java.time.Instant;

public record AdminOverviewResponse(
        String phase,
        String actorRole,
        long activeAdminCount,
        long activeTechnicianCount,
        int recentAuditEventCount,
        Instant generatedAt) {}
