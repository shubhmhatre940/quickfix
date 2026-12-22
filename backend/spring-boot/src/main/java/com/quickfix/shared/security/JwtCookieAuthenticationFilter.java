package com.quickfix.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtCookieAuthenticationFilter extends OncePerRequestFilter {

    public static final String ADMIN_ACCESS_COOKIE = "QF_ADMIN_ACCESS";
    public static final String TECH_ACCESS_COOKIE = "QF_TECH_ACCESS";

    private final ChannelTokenVerifier tokenVerifier;

    public JwtCookieAuthenticationFilter(ChannelTokenVerifier tokenVerifier) {
        this.tokenVerifier = tokenVerifier;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Optional<AuthChannel> channelOpt = resolveChannel(request.getRequestURI());
        if (channelOpt.isPresent() && SecurityContextHolder.getContext().getAuthentication() == null) {
            AuthChannel channel = channelOpt.get();
            String cookieName = channel == AuthChannel.ADMIN ? ADMIN_ACCESS_COOKIE : TECH_ACCESS_COOKIE;
            extractCookie(request, cookieName)
                    .flatMap(rawToken -> tokenVerifier.verifyAccessToken(rawToken, channel))
                    .ifPresent(principal -> {
                        var authorities = List.of(
                                new SimpleGrantedAuthority(principal.role().asAuthority()));
                        var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        MDC.put("channel", channel.name());
                    });
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("channel");
        }
    }

    private Optional<AuthChannel> resolveChannel(String requestUri) {
        if (requestUri == null) {
            return Optional.empty();
        }
        if (requestUri.startsWith("/api/admin/")) {
            return Optional.of(AuthChannel.ADMIN);
        }
        if (requestUri.startsWith("/api/technician/")
                || requestUri.startsWith("/api/offers/")
                || requestUri.startsWith("/api/jobs/")) {
            return Optional.of(AuthChannel.TECHNICIAN);
        }
        return Optional.empty();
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
}
