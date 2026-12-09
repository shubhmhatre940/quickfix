package com.quickfix.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public record SecurityAccessDeniedEvent(
        UUID actorUserId,
        String actorRole,
        String method,
        String path,
        String sourceIp,
        UUID sessionId,
        String reason) {

    public static SecurityAccessDeniedEvent fromRequest(HttpServletRequest request, AccessDeniedException ex) {
        UUID userId = null;
        String role = "ANONYMOUS";
        UUID sessionId = null;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedPrincipal principal) {
            userId = principal.userId();
            role = principal.role().name();
            sessionId = principal.sessionId();
        }

        String method = request.getMethod() != null ? request.getMethod() : "UNKNOWN";
        String path = request.getRequestURI() != null ? request.getRequestURI() : "UNKNOWN";
        String sourceIp = request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
        String reason =
                ex != null && ex.getMessage() != null && !ex.getMessage().isBlank()
                        ? ex.getMessage()
                        : "Access denied by role or security policy";

        return new SecurityAccessDeniedEvent(userId, role, method, path, sourceIp, sessionId, reason);
    }
}
