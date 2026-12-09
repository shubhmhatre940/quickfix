package com.quickfix.audit.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.shared.security.SecurityAccessDeniedEvent;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class SecurityAuditEventListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityAuditEventListener.class);

    private final AuditService auditService;

    public SecurityAuditEventListener(AuditService auditService) {
        this.auditService = auditService;
    }

    @EventListener
    public void onAccessDenied(SecurityAccessDeniedEvent event) {
        try {
            auditService.record(new AuditEventCommand(
                    event.actorUserId(),
                    event.actorRole(),
                    "SECURITY_ACCESS_DENIED",
                    "HTTP_ENDPOINT",
                    event.method() + " " + event.path(),
                    null,
                    Map.of("method", event.method(), "path", event.path()),
                    event.reason(),
                    event.sourceIp(),
                    event.sessionId()));
        } catch (RuntimeException ex) {
            LOGGER.warn("Unable to persist SECURITY_ACCESS_DENIED audit record for {}", event.path(), ex);
        }
    }
}
