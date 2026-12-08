package com.quickfix.identity.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.AdminLoginRequest;
import com.quickfix.identity.web.dto.AdminPrincipalResponse;
import com.quickfix.identity.web.dto.MfaSetupResponse;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.LoginRateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final SessionTokenService sessionTokenService;
    private final LoginRateLimiter loginRateLimiter;
    private final AuditService auditService;
    private final QuickFixAuthProperties authProperties;
    private final Clock clock;

    public AdminAuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            SessionTokenService sessionTokenService,
            LoginRateLimiter loginRateLimiter,
            AuditService auditService,
            QuickFixAuthProperties authProperties,
            Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.sessionTokenService = sessionTokenService;
        this.loginRateLimiter = loginRateLimiter;
        this.auditService = auditService;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AdminAuthSession login(AdminLoginRequest request, String clientIp, String userAgent) {
        String normalizedEmail = request.email().trim().toLowerCase();
        loginRateLimiter.checkAllowed("ADMIN_IP:" + clientIp);
        loginRateLimiter.checkAllowed("ADMIN_ACCT:" + normalizedEmail);

        Instant now = Instant.now(clock);
        UserEntity user = userRepository
                .findByEmailIgnoreCase(normalizedEmail)
                .filter(candidate -> candidate.getRole().isAdminRole())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials or MFA code"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "Admin account is not active");
        }

        if (user.isLockedAt(now)) {
            long remainingSeconds = Math.max(1L, user.getLockedUntil().getEpochSecond() - now.getEpochSecond());
            throw new ApiException(
                    HttpStatus.LOCKED,
                    "ACCOUNT_LOCKED",
                    "Account is temporarily locked due to repeated failed login attempts",
                    remainingSeconds);
        }

        boolean passwordMatches =
                user.getPasswordHash() != null && passwordEncoder.matches(request.password(), user.getPasswordHash());
        if (!passwordMatches) {
            handleFailedAttempt(user, now, clientIp, "Invalid password");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials or MFA code");
        }

        if (!user.isMfaEnabled() || user.getTotpSecretEncrypted() == null) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "MFA_REQUIRED", "Admin MFA must be enrolled before signing in");
        }

        String plainSecret = totpService.decryptSecret(user.getTotpSecretEncrypted());
        if (!totpService.verifyCode(plainSecret, request.totpCode())) {
            handleFailedAttempt(user, now, clientIp, "Invalid TOTP MFA code");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials or MFA code");
        }

        user.recordSuccessfulLogin(now);
        userRepository.save(user);

        SessionTokenService.IssuedSession session =
                sessionTokenService.issueNewSession(user, AuthChannel.ADMIN, clientIp, userAgent);

        auditService.record(new AuditEventCommand(
                user.getId(),
                user.getRole().name(),
                "ADMIN_LOGIN_SUCCESS",
                "AUTH_SESSION",
                session.sessionId().toString(),
                null,
                Map.of("channel", AuthChannel.ADMIN.name(), "mfaVerified", true),
                "Admin login with password and TOTP MFA",
                clientIp,
                session.sessionId()));

        return new AdminAuthSession(session.accessToken(), session.refreshToken(), toPrincipalResponse(user));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AdminAuthSession refresh(String rawRefreshToken, String clientIp, String userAgent) {
        loginRateLimiter.checkAllowed("ADMIN_REFRESH_IP:" + clientIp);
        SessionTokenService.IssuedSession session =
                sessionTokenService.rotateRefreshToken(rawRefreshToken, AuthChannel.ADMIN, clientIp, userAgent);
        return new AdminAuthSession(session.accessToken(), session.refreshToken(), toPrincipalResponse(session.user()));
    }

    @Transactional
    public void logout(String rawRefreshToken, AuthenticatedPrincipal principal, String clientIp) {
        sessionTokenService.revokeByRefreshToken(rawRefreshToken, AuthChannel.ADMIN);
        if (principal != null) {
            auditService.record(new AuditEventCommand(
                    principal.userId(),
                    principal.role().name(),
                    "ADMIN_LOGOUT",
                    "AUTH_SESSION",
                    principal.sessionId().toString(),
                    null,
                    Map.of("channel", AuthChannel.ADMIN.name()),
                    "Admin logged out",
                    clientIp,
                    principal.sessionId()));
        }
    }

    @Transactional(readOnly = true)
    public AdminPrincipalResponse getPrincipalProfile(UUID userId) {
        UserEntity user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User not found"));
        return toPrincipalResponse(user);
    }

    @Transactional
    public MfaSetupResponse initiateMfaRotation(AuthenticatedPrincipal principal, String clientIp) {
        UserEntity user = userRepository
                .findById(principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
        String base32Secret = totpService.generateBase32Secret();
        user.setPendingTotpSecret(totpService.encryptSecret(base32Secret), Instant.now(clock));
        userRepository.save(user);

        auditService.record(new AuditEventCommand(
                user.getId(),
                user.getRole().name(),
                "ADMIN_MFA_SETUP_INITIATED",
                "USER",
                user.getId().toString(),
                null,
                Map.of("mfaEnabled", user.isMfaEnabled()),
                "Admin initiated TOTP secret generation",
                clientIp,
                principal.sessionId()));

        String label = user.getEmail() != null ? user.getEmail() : user.getId().toString();
        String uri = totpService.buildOtpAuthUri(authProperties.totpIssuer(), label, base32Secret);
        return new MfaSetupResponse(base32Secret, uri);
    }

    @Transactional
    public AdminPrincipalResponse confirmMfa(AuthenticatedPrincipal principal, String totpCode, String clientIp) {
        UserEntity user = userRepository
                .findById(principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
        if (user.getTotpSecretEncrypted() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MFA_NOT_INITIATED", "MFA setup has not been initiated");
        }
        String plainSecret = totpService.decryptSecret(user.getTotpSecretEncrypted());
        if (!totpService.verifyCode(plainSecret, totpCode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOTP_CODE", "Invalid TOTP verification code");
        }
        boolean previous = user.isMfaEnabled();
        user.enableMfa(Instant.now(clock));
        userRepository.save(user);

        auditService.record(new AuditEventCommand(
                user.getId(),
                user.getRole().name(),
                "ADMIN_MFA_CONFIRMED",
                "USER",
                user.getId().toString(),
                Map.of("mfaEnabled", previous),
                Map.of("mfaEnabled", true),
                "Admin confirmed TOTP MFA enrollment",
                clientIp,
                principal.sessionId()));

        return toPrincipalResponse(user);
    }

    public AdminPrincipalResponse toPrincipalResponse(UserEntity user) {
        return new AdminPrincipalResponse(
                user.getId(), user.getDisplayName(), user.getRole().name(), user.isMfaEnabled(), user.getLastLoginAt());
    }

    private void handleFailedAttempt(UserEntity user, Instant now, String clientIp, String reason) {
        Instant lockUntil = now.plus(Duration.ofMinutes(authProperties.lockoutDurationMinutes()));
        int previousAttempts = user.getFailedLoginAttempts();
        user.recordFailedLogin(authProperties.maxFailedLoginAttempts(), lockUntil, now);
        userRepository.save(user);

        boolean lockedNow = user.isLockedAt(now);
        auditService.record(new AuditEventCommand(
                user.getId(),
                user.getRole().name(),
                lockedNow ? "ADMIN_ACCOUNT_LOCKED" : "ADMIN_LOGIN_FAILED",
                "USER",
                user.getId().toString(),
                Map.of("failedLoginAttempts", previousAttempts),
                Map.of("failedLoginAttempts", user.getFailedLoginAttempts(), "locked", lockedNow),
                reason,
                clientIp,
                null));
    }

    public record AdminAuthSession(String accessToken, String refreshToken, AdminPrincipalResponse principal) {}
}
