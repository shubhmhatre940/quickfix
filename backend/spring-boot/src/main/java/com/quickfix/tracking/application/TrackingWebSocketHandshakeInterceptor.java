package com.quickfix.tracking.application;

import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.ChannelTokenVerifier;
import com.quickfix.shared.security.JwtCookieAuthenticationFilter;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * Extracts authenticated admin/technician cookies and optional customer tracking tokens from the
 * WebSocket HTTP upgrade request into STOMP session attributes so {@link StompAuthorizationChannelInterceptor}
 * can enforce topic-level authorisation on every SUBSCRIBE frame.
 */
@Component
public class TrackingWebSocketHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_ADMIN_PRINCIPAL = "qf.ws.adminPrincipal";
    public static final String ATTR_TECH_PRINCIPAL = "qf.ws.techPrincipal";
    public static final String ATTR_TRACKING_TOKEN = "qf.ws.trackingToken";
    public static final String ATTR_SOURCE_IP = "qf.ws.sourceIp";

    private final ChannelTokenVerifier tokenVerifier;

    public TrackingWebSocketHandshakeInterceptor(ChannelTokenVerifier tokenVerifier) {
        this.tokenVerifier = tokenVerifier;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {
        if (request instanceof ServletServerHttpRequest servletReq) {
            HttpServletRequest httpReq = servletReq.getServletRequest();
            attributes.put(ATTR_SOURCE_IP, httpReq.getRemoteAddr());

            extractCookie(httpReq, JwtCookieAuthenticationFilter.ADMIN_ACCESS_COOKIE)
                    .flatMap(tok -> tokenVerifier.verifyAccessToken(tok, AuthChannel.ADMIN))
                    .ifPresent(principal -> attributes.put(ATTR_ADMIN_PRINCIPAL, principal));

            extractCookie(httpReq, JwtCookieAuthenticationFilter.TECH_ACCESS_COOKIE)
                    .flatMap(tok -> tokenVerifier.verifyAccessToken(tok, AuthChannel.TECHNICIAN))
                    .ifPresent(principal -> attributes.put(ATTR_TECH_PRINCIPAL, principal));

            String queryToken = httpReq.getParameter("token");
            if (queryToken != null && !queryToken.isBlank()) {
                attributes.put(ATTR_TRACKING_TOKEN, queryToken.trim());
            }
        }
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
        // No post-handshake state mutations needed
    }

    private Optional<String> extractCookie(HttpServletRequest request, String cookieName) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())
                    && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    static AuthenticatedPrincipal extractAdminPrincipal(Map<String, Object> sessionAttrs) {
        if (sessionAttrs == null) {
            return null;
        }
        Object obj = sessionAttrs.get(ATTR_ADMIN_PRINCIPAL);
        return obj instanceof AuthenticatedPrincipal p ? p : null;
    }

    static AuthenticatedPrincipal extractTechPrincipal(Map<String, Object> sessionAttrs) {
        if (sessionAttrs == null) {
            return null;
        }
        Object obj = sessionAttrs.get(ATTR_TECH_PRINCIPAL);
        return obj instanceof AuthenticatedPrincipal p ? p : null;
    }
}
