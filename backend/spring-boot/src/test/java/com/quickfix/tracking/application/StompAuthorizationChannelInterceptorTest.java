package com.quickfix.tracking.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.QuickFixRole;
import com.quickfix.tracking.api.CustomerTrackingService;
import com.quickfix.tracking.api.VerifiedTrackingTokenDto;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;

class StompAuthorizationChannelInterceptorTest {

    private CustomerTrackingService customerTrackingService;
    private AuditService auditService;
    private StompAuthorizationChannelInterceptor interceptor;
    private MessageChannel channel;

    @BeforeEach
    void setUp() {
        customerTrackingService = mock(CustomerTrackingService.class);
        auditService = mock(AuditService.class);
        channel = mock(MessageChannel.class);
        interceptor = new StompAuthorizationChannelInterceptor(customerTrackingService, auditService);
    }

    @Test
    void allowsOperationsAdminOnAdminLiveOperationsAndAuditsSubscription() {
        AuthenticatedPrincipal opsAdmin = new AuthenticatedPrincipal(
                UUID.randomUUID(), "ops@test", QuickFixRole.OPERATIONS_ADMIN, AuthChannel.ADMIN, UUID.randomUUID());
        Message<?> msg = subscribeMessage(
                StompAuthorizationChannelInterceptor.ADMIN_LIVE_OPERATIONS_TOPIC,
                Map.of(TrackingWebSocketHandshakeInterceptor.ATTR_ADMIN_PRINCIPAL, opsAdmin),
                null);

        assertThat(interceptor.preSend(msg, channel)).isNotNull();
        ArgumentCaptor<AuditEventCommand> captor = ArgumentCaptor.forClass(AuditEventCommand.class);
        verify(auditService).record(captor.capture());
        assertThat(captor.getValue().action()).isEqualTo("WEBSOCKET_ADMIN_LIVE_OPERATIONS_SUBSCRIBED");
    }

    @Test
    void rejectsUnauthorizedRolesAndAnonymousOnAdminLiveOperationsAndLogsSecurityAudit() {
        AuthenticatedPrincipal financeAdmin = new AuthenticatedPrincipal(
                UUID.randomUUID(), "fin@test", QuickFixRole.FINANCE_ADMIN, AuthChannel.ADMIN, UUID.randomUUID());
        Message<?> financeSub = subscribeMessage(
                StompAuthorizationChannelInterceptor.ADMIN_LIVE_OPERATIONS_TOPIC,
                Map.of(TrackingWebSocketHandshakeInterceptor.ATTR_ADMIN_PRINCIPAL, financeAdmin),
                null);

        assertThatThrownBy(() -> interceptor.preSend(financeSub, channel)).isInstanceOf(AccessDeniedException.class);

        AuthenticatedPrincipal tech = new AuthenticatedPrincipal(
                UUID.randomUUID(), "+919000050001", QuickFixRole.TECHNICIAN, AuthChannel.TECHNICIAN, UUID.randomUUID());
        Message<?> techSub = subscribeMessage(
                StompAuthorizationChannelInterceptor.ADMIN_LIVE_OPERATIONS_TOPIC,
                Map.of(TrackingWebSocketHandshakeInterceptor.ATTR_TECH_PRINCIPAL, tech),
                null);

        assertThatThrownBy(() -> interceptor.preSend(techSub, channel)).isInstanceOf(AccessDeniedException.class);

        ArgumentCaptor<AuditEventCommand> captor = ArgumentCaptor.forClass(AuditEventCommand.class);
        verify(auditService, org.mockito.Mockito.times(2)).record(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(cmd -> assertThat(cmd.action()).isEqualTo("SECURITY_WEBSOCKET_ACCESS_DENIED"));
    }

    @Test
    void authorizesBookingTopicOnlyForMatchingValidTrackingTokenAndRejectsCrossBookingOrMissingToken() {
        UUID bookingA = UUID.randomUUID();
        UUID bookingB = UUID.randomUUID();

        when(customerTrackingService.verifyTokenForBooking("valid-token-A", bookingA))
                .thenReturn(new VerifiedTrackingTokenDto(
                        UUID.randomUUID(), bookingA, Instant.now().plusSeconds(3600)));
        when(customerTrackingService.verifyTokenForBooking("valid-token-A", bookingB))
                .thenThrow(new ApiException(HttpStatus.FORBIDDEN, "TRACKING_CROSS_BOOKING_DENIED", "Mismatch"));

        // Matching booking succeeds
        Message<?> ok =
                subscribeMessage("/topic/booking/" + bookingA + "/technician-location", Map.of(), "valid-token-A");
        assertThat(interceptor.preSend(ok, channel)).isNotNull();

        // Cross-booking token fails and logs security audit
        Message<?> crossBooking =
                subscribeMessage("/topic/booking/" + bookingB + "/technician-location", Map.of(), "valid-token-A");
        assertThatThrownBy(() -> interceptor.preSend(crossBooking, channel)).isInstanceOf(AccessDeniedException.class);

        // Missing token fails and logs security audit
        Message<?> missing = subscribeMessage("/topic/booking/" + bookingA + "/technician-location", Map.of(), null);
        assertThatThrownBy(() -> interceptor.preSend(missing, channel)).isInstanceOf(AccessDeniedException.class);

        verify(auditService, org.mockito.Mockito.times(2)).record(any());
    }

    private Message<?> subscribeMessage(String destination, Map<String, Object> sessionAttrs, String trackingToken) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setSessionAttributes(new HashMap<>(sessionAttrs));
        if (trackingToken != null) {
            accessor.setNativeHeader(StompAuthorizationChannelInterceptor.TRACKING_TOKEN_HEADER, trackingToken);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
