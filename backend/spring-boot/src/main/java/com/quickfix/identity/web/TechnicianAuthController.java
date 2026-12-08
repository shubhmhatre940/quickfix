package com.quickfix.identity.web;

import com.quickfix.identity.application.AuthCookieService;
import com.quickfix.identity.application.TechnicianAuthService;
import com.quickfix.identity.web.dto.CsrfTokenResponse;
import com.quickfix.identity.web.dto.TechnicianLoginRequest;
import com.quickfix.identity.web.dto.TechnicianPrincipalResponse;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/technician")
@Tag(name = "Technician Authentication", description = "Technician portal login, refresh rotation, CSRF, and profile")
public class TechnicianAuthController {

    private final TechnicianAuthService technicianAuthService;
    private final AuthCookieService authCookieService;

    public TechnicianAuthController(TechnicianAuthService technicianAuthService, AuthCookieService authCookieService) {
        this.technicianAuthService = technicianAuthService;
        this.authCookieService = authCookieService;
    }

    @GetMapping("/auth/csrf")
    @Operation(summary = "Bootstrap CSRF cookie and header token for Technician Portal")
    public CsrfTokenResponse csrf(CsrfToken csrfToken) {
        return new CsrfTokenResponse(csrfToken.getHeaderName(), csrfToken.getParameterName(), csrfToken.getToken());
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Authenticate technician with registered E.164 phone number and password")
    public TechnicianPrincipalResponse login(
            @Valid @RequestBody TechnicianLoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        TechnicianAuthService.TechnicianAuthSession session =
                technicianAuthService.login(request, resolveClientIp(httpRequest), httpRequest.getHeader("User-Agent"));
        authCookieService.attachSessionCookies(
                httpResponse, AuthChannel.TECHNICIAN, session.accessToken(), session.refreshToken());
        return session.principal();
    }

    @PostMapping("/auth/refresh")
    @Operation(summary = "Rotate technician refresh cookie and issue a fresh short-lived access cookie")
    public TechnicianPrincipalResponse refresh(
            @CookieValue(name = AuthCookieService.TECH_REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        TechnicianAuthService.TechnicianAuthSession session = technicianAuthService.refresh(
                refreshToken, resolveClientIp(httpRequest), httpRequest.getHeader("User-Agent"));
        authCookieService.attachSessionCookies(
                httpResponse, AuthChannel.TECHNICIAN, session.accessToken(), session.refreshToken());
        return session.principal();
    }

    @PostMapping("/auth/logout")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @SecurityRequirement(name = "technicianCookieAuth")
    @Operation(summary = "Revoke technician refresh session and clear technician cookies")
    public ResponseEntity<Void> logout(
            @CookieValue(name = AuthCookieService.TECH_REFRESH_COOKIE, required = false) String refreshToken,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        technicianAuthService.logout(refreshToken, principal, resolveClientIp(httpRequest));
        authCookieService.clearSessionCookies(httpResponse, AuthChannel.TECHNICIAN);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @SecurityRequirement(name = "technicianCookieAuth")
    @Operation(summary = "Return the currently authenticated technician profile")
    public TechnicianPrincipalResponse me(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return technicianAuthService.getPrincipalProfile(principal.userId());
    }

    private String resolveClientIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
