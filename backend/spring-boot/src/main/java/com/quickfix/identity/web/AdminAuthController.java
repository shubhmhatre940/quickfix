package com.quickfix.identity.web;

import com.quickfix.identity.application.AdminAuthService;
import com.quickfix.identity.application.AuthCookieService;
import com.quickfix.identity.web.dto.AdminLoginRequest;
import com.quickfix.identity.web.dto.AdminPrincipalResponse;
import com.quickfix.identity.web.dto.CsrfTokenResponse;
import com.quickfix.identity.web.dto.MfaConfirmRequest;
import com.quickfix.identity.web.dto.MfaSetupResponse;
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
@RequestMapping("/api/admin/auth")
@Tag(
        name = "Admin Authentication",
        description = "Admin login (password + TOTP MFA), refresh rotation, CSRF, and MFA setup")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;
    private final AuthCookieService authCookieService;

    public AdminAuthController(AdminAuthService adminAuthService, AuthCookieService authCookieService) {
        this.adminAuthService = adminAuthService;
        this.authCookieService = authCookieService;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Bootstrap CSRF cookie and header token for Admin Dashboard")
    public CsrfTokenResponse csrf(CsrfToken csrfToken) {
        return new CsrfTokenResponse(csrfToken.getHeaderName(), csrfToken.getParameterName(), csrfToken.getToken());
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate admin with email, password, and 6-digit TOTP MFA code")
    public AdminPrincipalResponse login(
            @Valid @RequestBody AdminLoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AdminAuthService.AdminAuthSession session =
                adminAuthService.login(request, resolveClientIp(httpRequest), httpRequest.getHeader("User-Agent"));
        authCookieService.attachSessionCookies(
                httpResponse, AuthChannel.ADMIN, session.accessToken(), session.refreshToken());
        return session.principal();
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate admin refresh cookie and issue a fresh short-lived access cookie")
    public AdminPrincipalResponse refresh(
            @CookieValue(name = AuthCookieService.ADMIN_REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AdminAuthService.AdminAuthSession session = adminAuthService.refresh(
                refreshToken, resolveClientIp(httpRequest), httpRequest.getHeader("User-Agent"));
        authCookieService.attachSessionCookies(
                httpResponse, AuthChannel.ADMIN, session.accessToken(), session.refreshToken());
        return session.principal();
    }

    @PostMapping("/logout")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @SecurityRequirement(name = "adminCookieAuth")
    @Operation(summary = "Revoke admin refresh session and clear admin authentication cookies")
    public ResponseEntity<Void> logout(
            @CookieValue(name = AuthCookieService.ADMIN_REFRESH_COOKIE, required = false) String refreshToken,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        adminAuthService.logout(refreshToken, principal, resolveClientIp(httpRequest));
        authCookieService.clearSessionCookies(httpResponse, AuthChannel.ADMIN);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @SecurityRequirement(name = "adminCookieAuth")
    @Operation(summary = "Return the currently authenticated admin principal profile")
    public AdminPrincipalResponse me(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return adminAuthService.getPrincipalProfile(principal.userId());
    }

    @PostMapping("/mfa/setup")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @SecurityRequirement(name = "adminCookieAuth")
    @Operation(summary = "Generate a new encrypted TOTP MFA secret for the authenticated admin")
    public MfaSetupResponse setupMfa(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest httpRequest) {
        return adminAuthService.initiateMfaRotation(principal, resolveClientIp(httpRequest));
    }

    @PostMapping("/mfa/confirm")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @SecurityRequirement(name = "adminCookieAuth")
    @Operation(summary = "Confirm TOTP MFA enrollment with a valid 6-digit code")
    public AdminPrincipalResponse confirmMfa(
            @Valid @RequestBody MfaConfirmRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return adminAuthService.confirmMfa(principal, request.totpCode(), resolveClientIp(httpRequest));
    }

    private String resolveClientIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
