package com.quickfix.audit.api;

import java.util.Map;
import java.util.UUID;

public record AuditEventCommand(
        UUID actorUserId,
        String actorRole,
        String action,
        String objectType,
        String objectId,
        Map<String, Object> beforeState,
        Map<String, Object> afterState,
        String reason,
        String sourceIp,
        UUID sessionId) {}
