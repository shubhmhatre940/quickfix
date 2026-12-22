package com.quickfix.tracking.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.QuickFixRole;
import com.quickfix.tracking.api.CustomerTrackingService;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Enforces strict backend authorisation on every STOMP SUBSCRIBE frame (and denies client SEND):
 * - /topic/admin/live-operations: SUPER_ADMIN or OPERATIONS_ADMIN authenticated via admin cookie only.
 * - /topic/booking/{id}/technician-location: valid, non-expired, non-revoked tracking token scoped
 *   exclusively to booking {id}.
 * All unauthorised attempts are rejected and recorded in audit_logs.
 */
@Component
public class StompAuthorizationChannelInterceptor implements ChannelInterceptor {

    public static final String ADMIN_LIVE_OPERATIONS_TOPIC = "/topic/admin/live-operations";
    public static final String TRACKING_TOKEN_HEADER = "X-Tracking-Token";

    private static final Logger LOGGER = LoggerFactory.getLogger(StompAuthorizationChannelInterceptor.class);
    private static final Pattern BOOKING_TOPIC_PATTERN =
            Pattern.compile("^/topic/booking/([0-9a-fA-F\\-]{36})/technician-location$");
    private static final Set<QuickFixRole> LIVE_MAP_ADMIN_ROLES =
            Set.of(QuickFixRole.SUPER_ADMIN, QuickFixRole.OPERATIONS_ADMIN);

    private final CustomerTrackingService customerTrackingService;
    private final AuditService auditService;

    public StompAuthorizationChannelInterceptor(
            CustomerTrackingService customerTrackingService, AuditService auditService) {
        this.customerTrackingService = customerTrackingService;
        this.auditService = auditService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
        StompCommand command = accessor.getCommand();
        if (command == null) {
            return message;
        }
        if (command == StompCommand.SEND) {
            denyAndAudit(accessor, accessor.getDestination(), "Client STOMP SEND is not permitted");
        }
        if (command == StompCommand.SUBSCRIBE) {
            authorizeSubscribe(accessor);
        }
        return message;
    }

    private void authorizeSubscribe(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null || destination.isBlank()) {
            denyAndAudit(accessor, "<missing>", "Missing STOMP subscribe destination");
            return;
        }

        if (ADMIN_LIVE_OPERATIONS_TOPIC.equals(destination)) {
            AuthenticatedPrincipal admin =
                    TrackingWebSocketHandshakeInterceptor.extractAdminPrincipal(accessor.getSessionAttributes());
            if (admin == null || !LIVE_MAP_ADMIN_ROLES.contains(admin.role())) {
                denyAndAudit(accessor, destination, "Requires SUPER_ADMIN or OPERATIONS_ADMIN role");
                return;
            }
            auditService.record(new AuditEventCommand(
                    admin.userId(),
                    admin.role().name(),
                    "WEBSOCKET_ADMIN_LIVE_OPERATIONS_SUBSCRIBED",
                    "WEBSOCKET_TOPIC",
                    destination,
                    null,
                    Map.of("topic", destination),
                    "Authorised operational admin subscribed to live operations topic",
                    sourceIp(accessor),
                    admin.sessionId()));
            return;
        }

        Matcher bookingMatcher = BOOKING_TOPIC_PATTERN.matcher(destination);
        if (bookingMatcher.matches()) {
            UUID bookingId = UUID.fromString(bookingMatcher.group(1));
            String rawToken = resolveTrackingToken(accessor);
            if (rawToken == null || rawToken.isBlank()) {
                denyAndAudit(accessor, destination, "Missing booking tracking token");
                return;
            }
            try {
                customerTrackingService.verifyTokenForBooking(rawToken, bookingId);
                return;
            } catch (ApiException ex) {
                denyAndAudit(accessor, destination, ex.getCode() + ": " + ex.getMessage());
                return;
            }
        }

        denyAndAudit(accessor, destination, "Subscription to unknown topic denied by default");
    }

    private String resolveTrackingToken(StompHeaderAccessor accessor) {
        String headerVal = accessor.getFirstNativeHeader(TRACKING_TOKEN_HEADER);
        if (headerVal != null && !headerVal.isBlank()) {
            return headerVal.trim();
        }
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs != null && attrs.get(TrackingWebSocketHandshakeInterceptor.ATTR_TRACKING_TOKEN) instanceof String s) {
            return s;
        }
        return null;
    }

    private void denyAndAudit(StompHeaderAccessor accessor, String destination, String reason) {
        AuthenticatedPrincipal admin =
                TrackingWebSocketHandshakeInterceptor.extractAdminPrincipal(accessor.getSessionAttributes());
        AuthenticatedPrincipal tech =
                TrackingWebSocketHandshakeInterceptor.extractTechPrincipal(accessor.getSessionAttributes());
        AuthenticatedPrincipal actor = admin != null ? admin : tech;

        LOGGER.warn(
                "Rejected unauthorised STOMP subscription to {} (actorRole={}, reason={})",
                destination,
                actor != null ? actor.role().name() : "ANONYMOUS",
                reason);

        auditService.record(new AuditEventCommand(
                actor != null ? actor.userId() : null,
                actor != null ? actor.role().name() : "ANONYMOUS",
                "SECURITY_WEBSOCKET_ACCESS_DENIED",
                "WEBSOCKET_TOPIC",
                destination != null ? destination : "<none>",
                null,
                Map.of("topic", destination != null ? destination : "<none>", "reason", reason),
                "Unauthorised WebSocket STOMP request rejected",
                sourceIp(accessor),
                actor != null ? actor.sessionId() : null));

        throw new AccessDeniedException("Unauthorised WebSocket access: " + reason);
    }

    private String sourceIp(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs != null && attrs.get(TrackingWebSocketHandshakeInterceptor.ATTR_SOURCE_IP) instanceof String ip) {
            return ip;
        }
        return "websocket";
    }
}
