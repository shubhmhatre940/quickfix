package com.quickfix.audit.api;

import java.time.Instant;
import java.util.UUID;

public record AuditLogView(
        UUID id,
        UUID actorUserId,
        String actorRole,
        String action,
        String objectType,
        String objectId,
        String beforeStateJson,
        String afterStateJson,
        String reason,
        String correlationId,
        String sourceIp,
        UUID sessionId,
        Instant createdAt) {}
