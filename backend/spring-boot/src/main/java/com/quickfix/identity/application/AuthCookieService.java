package com.quickfix.identity.application;

import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.config.QuickFixSecurityProperties;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.JwtCookieAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
public class AuthCookieService {

    public static final String ADMIN_REFRESH_COOKIE = "QF_ADMIN_REFRESH";
    public static final String TECH_REFRESH_COOKIE = "QF_TECH_REFRESH";

    private final QuickFixSecurityProperties securityProperties;
    private final QuickFixAuthProperties authProperties;

    public AuthCookieService(QuickFixSecurityProperties securityProperties, QuickFixAuthProperties authProperties) {
        this.securityProperties = securityProperties;
        this.authProperties = authProperties;
    }

    public void attachSessionCookies(
            HttpServletResponse response, AuthChannel channel, String accessToken, String refreshToken) {
        if (channel == AuthChannel.ADMIN) {
            addCookie(
                    response,
                    JwtCookieAuthenticationFilter.ADMIN_ACCESS_COOKIE,
                    accessToken,
                    "/api/admin",
                    Duration.ofMinutes(authProperties.adminAccessTokenMinutes()));
            addCookie(
                    response,
                    ADMIN_REFRESH_COOKIE,
                    refreshToken,
                    "/api/admin/auth",
                    Duration.ofHours(authProperties.adminRefreshTokenHours()));
        } else {
            addCookie(
                    response,
                    JwtCookieAuthenticationFilter.TECH_ACCESS_COOKIE,
                    accessToken,
                    "/api/technician",
                    Duration.ofMinutes(authProperties.technicianAccessTokenMinutes()));
            addCookie(
                    response,
                    TECH_REFRESH_COOKIE,
                    refreshToken,
                    "/api/technician/auth",
                    Duration.ofDays(authProperties.technicianRefreshTokenDays()));
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    public void clearSessionCookies(HttpServletResponse response, AuthChannel channel) {
        if (channel == AuthChannel.ADMIN) {
            addCookie(response, JwtCookieAuthenticationFilter.ADMIN_ACCESS_COOKIE, "", "/api/admin", Duration.ZERO);
            addCookie(response, ADMIN_REFRESH_COOKIE, "", "/api/admin/auth", Duration.ZERO);
        } else {
            addCookie(response, JwtCookieAuthenticationFilter.TECH_ACCESS_COOKIE, "", "/api/technician", Duration.ZERO);
            addCookie(response, TECH_REFRESH_COOKIE, "", "/api/technician/auth", Duration.ZERO);
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    private void addCookie(HttpServletResponse response, String name, String value, String path, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(securityProperties.cookieSecure())
                .sameSite(securityProperties.cookieSameSite())
                .path(path)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
