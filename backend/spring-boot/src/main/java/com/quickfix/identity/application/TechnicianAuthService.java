package com.quickfix.identity.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.TechnicianCredentialEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.TechnicianLoginRequest;
import com.quickfix.identity.web.dto.TechnicianPrincipalResponse;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.LoginRateLimiter;
import com.quickfix.shared.security.QuickFixRole;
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
public class TechnicianAuthService {

    private final UserRepository userRepository;
    private final TechnicianCredentialRepository credentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionTokenService sessionTokenService;
    private final LoginRateLimiter loginRateLimiter;
    private final AuditService auditService;
    private final QuickFixAuthProperties authProperties;
    private final Clock clock;

    public TechnicianAuthService(
            UserRepository userRepository,
            TechnicianCredentialRepository credentialRepository,
            PasswordEncoder passwordEncoder,
            SessionTokenService sessionTokenService,
            LoginRateLimiter loginRateLimiter,
            AuditService auditService,
            QuickFixAuthProperties authProperties,
            Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionTokenService = sessionTokenService;
        this.loginRateLimiter = loginRateLimiter;
        this.auditService = auditService;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TechnicianAuthSession login(TechnicianLoginRequest request, String clientIp, String userAgent) {
        String phone = request.phoneE164().trim();
        loginRateLimiter.checkAllowed("TECH_IP:" + clientIp);
        loginRateLimiter.checkAllowed("TECH_ACCT:" + phone);

        Instant now = Instant.now(clock);
        UserEntity user = userRepository
                .findByPhoneE164(phone)
                .filter(candidate -> candidate.getRole() == QuickFixRole.TECHNICIAN)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid phone number or password"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "TECHNICIAN_NOT_ACTIVE",
                    "Technician account must be approved and active to sign in");
        }

        TechnicianCredentialEntity credential = credentialRepository
                .findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid phone number or password"));

        if (credential.isLockedAt(now)) {
            long remainingSeconds = Math.max(1L, credential.getLockedUntil().getEpochSecond() - now.getEpochSecond());
            throw new ApiException(
                    HttpStatus.LOCKED,
                    "ACCOUNT_LOCKED",
                    "Account is temporarily locked due to repeated failed login attempts",
                    remainingSeconds);
        }

        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            Instant lockUntil = now.plus(Duration.ofMinutes(authProperties.lockoutDurationMinutes()));
            int previousAttempts = credential.getFailedLoginAttempts();
            credential.recordFailedLogin(authProperties.maxFailedLoginAttempts(), lockUntil, now);
            credentialRepository.save(credential);

            boolean lockedNow = credential.isLockedAt(now);
            auditService.record(new AuditEventCommand(
                    user.getId(),
                    QuickFixRole.TECHNICIAN.name(),
                    lockedNow ? "TECHNICIAN_ACCOUNT_LOCKED" : "TECHNICIAN_LOGIN_FAILED",
                    "TECHNICIAN_CREDENTIAL",
                    user.getId().toString(),
                    Map.of("failedLoginAttempts", previousAttempts),
                    Map.of("failedLoginAttempts", credential.getFailedLoginAttempts(), "locked", lockedNow),
                    "Invalid technician password",
                    clientIp,
                    null));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid phone number or password");
        }

        credential.recordSuccessfulLogin(now);
        credentialRepository.save(credential);
        user.recordSuccessfulLogin(now);
        userRepository.save(user);

        SessionTokenService.IssuedSession session =
                sessionTokenService.issueNewSession(user, AuthChannel.TECHNICIAN, clientIp, userAgent);

        auditService.record(new AuditEventCommand(
                user.getId(),
                QuickFixRole.TECHNICIAN.name(),
                "TECHNICIAN_LOGIN_SUCCESS",
                "AUTH_SESSION",
                session.sessionId().toString(),
                null,
                Map.of("channel", AuthChannel.TECHNICIAN.name()),
                "Technician portal login",
                clientIp,
                session.sessionId()));

        return new TechnicianAuthSession(session.accessToken(), session.refreshToken(), toPrincipalResponse(user));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TechnicianAuthSession refresh(String rawRefreshToken, String clientIp, String userAgent) {
        loginRateLimiter.checkAllowed("TECH_REFRESH_IP:" + clientIp);
        SessionTokenService.IssuedSession session =
                sessionTokenService.rotateRefreshToken(rawRefreshToken, AuthChannel.TECHNICIAN, clientIp, userAgent);
        return new TechnicianAuthSession(
                session.accessToken(), session.refreshToken(), toPrincipalResponse(session.user()));
    }

    @Transactional
    public void logout(String rawRefreshToken, AuthenticatedPrincipal principal, String clientIp) {
        sessionTokenService.revokeByRefreshToken(rawRefreshToken, AuthChannel.TECHNICIAN);
        if (principal != null) {
            auditService.record(new AuditEventCommand(
                    principal.userId(),
                    QuickFixRole.TECHNICIAN.name(),
                    "TECHNICIAN_LOGOUT",
                    "AUTH_SESSION",
                    principal.sessionId().toString(),
                    null,
                    Map.of("channel", AuthChannel.TECHNICIAN.name()),
                    "Technician logged out",
                    clientIp,
                    principal.sessionId()));
        }
    }

    @Transactional(readOnly = true)
    public TechnicianPrincipalResponse getPrincipalProfile(UUID userId) {
        UserEntity user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User not found"));
        return toPrincipalResponse(user);
    }

    public TechnicianPrincipalResponse toPrincipalResponse(UserEntity user) {
        return new TechnicianPrincipalResponse(
                user.getId(),
                user.getDisplayName(),
                user.getRole().name(),
                user.getAccountStatus().name(),
                user.getLastLoginAt());
    }

    public record TechnicianAuthSession(
            String accessToken, String refreshToken, TechnicianPrincipalResponse principal) {}
}
