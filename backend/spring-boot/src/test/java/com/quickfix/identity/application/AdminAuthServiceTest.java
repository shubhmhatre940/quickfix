package com.quickfix.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.AdminLoginRequest;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.config.QuickFixSecurityProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.LoginRateLimiter;
import com.quickfix.shared.security.QuickFixRole;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminAuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");
    private static final String AES_KEY =
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private TotpService totpService;
    private SessionTokenService sessionTokenService;
    private AuditService auditService;
    private AdminAuthService adminAuthService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        userRepository = mock(UserRepository.class);
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        QuickFixSecurityProperties secProps = new QuickFixSecurityProperties(
                "admin-secret-at-least-32-chars-0001", "tech-secret-at-least-32-chars-0002", AES_KEY, false, "Lax");
        QuickFixAuthProperties authProps =
                new QuickFixAuthProperties(15, 8, 15, 7, 3, 15, 20, 60, "QuickFix Admin", false, "", "", "", "", "");
        totpService = new TotpService(secProps, fixedClock);
        sessionTokenService = mock(SessionTokenService.class);
        auditService = mock(AuditService.class);
        LoginRateLimiter rateLimiter = new LoginRateLimiter(authProps, fixedClock);
        adminAuthService = new AdminAuthService(
                userRepository,
                passwordEncoder,
                totpService,
                sessionTokenService,
                rateLimiter,
                auditService,
                authProps,
                fixedClock);
    }

    @Test
    void locksAdminAccountAfterMaxFailedAttemptsAndAuditsLockout() {
        String secret = totpService.generateBase32Secret();
        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                null,
                "admin@quickfix.test",
                "Test Super Admin",
                QuickFixRole.SUPER_ADMIN,
                AccountStatus.ACTIVE,
                passwordEncoder.encode("CorrectPassword!1"),
                totpService.encryptSecret(secret),
                true,
                NOW);
        when(userRepository.findByEmailIgnoreCase("admin@quickfix.test")).thenReturn(Optional.of(admin));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> adminAuthService.login(
                            new AdminLoginRequest("admin@quickfix.test", "WrongPass123", "123456"),
                            "127.0.0.1",
                            "JUnit"))
                    .isInstanceOf(ApiException.class)
                    .extracting(ex -> ((ApiException) ex).getStatus())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        assertThat(admin.isLockedAt(NOW)).isTrue();
        ArgumentCaptor<AuditEventCommand> auditCaptor = ArgumentCaptor.forClass(AuditEventCommand.class);
        verify(auditService, org.mockito.Mockito.times(3)).record(auditCaptor.capture());
        assertThat(auditCaptor.getAllValues().get(2).action()).isEqualTo("ADMIN_ACCOUNT_LOCKED");

        assertThatThrownBy(() -> adminAuthService.login(
                        new AdminLoginRequest(
                                "admin@quickfix.test", "CorrectPassword!1", totpService.generateCurrentCode(secret)),
                        "127.0.0.1",
                        "JUnit"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.LOCKED);
    }

    @Test
    void rejectsAdminLoginWhenTotpCodeIsInvalid() {
        String secret = totpService.generateBase32Secret();
        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                null,
                "ops@quickfix.test",
                "Ops Admin",
                QuickFixRole.OPERATIONS_ADMIN,
                AccountStatus.ACTIVE,
                passwordEncoder.encode("CorrectPassword!1"),
                totpService.encryptSecret(secret),
                true,
                NOW);
        when(userRepository.findByEmailIgnoreCase("ops@quickfix.test")).thenReturn(Optional.of(admin));

        String validCode = totpService.generateCurrentCode(secret);
        String wrongCode = validCode.equals("000000") ? "999999" : "000000";

        assertThatThrownBy(() -> adminAuthService.login(
                        new AdminLoginRequest("ops@quickfix.test", "CorrectPassword!1", wrongCode),
                        "127.0.0.1",
                        "JUnit"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(auditService).record(any(AuditEventCommand.class));
    }
}
