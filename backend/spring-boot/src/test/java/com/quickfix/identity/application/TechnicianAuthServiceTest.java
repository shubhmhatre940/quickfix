package com.quickfix.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.TechnicianCredentialEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.TechnicianLoginRequest;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.LoginRateLimiter;
import com.quickfix.shared.security.QuickFixRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class TechnicianAuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");

    private UserRepository userRepository;
    private TechnicianCredentialRepository credentialRepository;
    private PasswordEncoder passwordEncoder;
    private AuditService auditService;
    private TechnicianAuthService technicianAuthService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        userRepository = mock(UserRepository.class);
        credentialRepository = mock(TechnicianCredentialRepository.class);
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        auditService = mock(AuditService.class);
        QuickFixAuthProperties authProps =
                new QuickFixAuthProperties(15, 8, 15, 7, 3, 15, 20, 60, "QuickFix Admin", false, "", "", "", "", "");
        technicianAuthService = new TechnicianAuthService(
                userRepository,
                credentialRepository,
                passwordEncoder,
                mock(SessionTokenService.class),
                new LoginRateLimiter(authProps, fixedClock),
                auditService,
                authProps,
                fixedClock);
    }

    @Test
    void rejectsPendingVerificationTechnician() {
        UserEntity pendingTech = new UserEntity(
                UUID.randomUUID(),
                "+919000000099",
                null,
                "Pending Tech",
                QuickFixRole.TECHNICIAN,
                AccountStatus.PENDING_VERIFICATION,
                null,
                null,
                false,
                NOW);
        when(userRepository.findByPhoneE164("+919000000099")).thenReturn(Optional.of(pendingTech));

        assertThatThrownBy(() -> technicianAuthService.login(
                        new TechnicianLoginRequest("+919000000099", "TechPassword!1"), "127.0.0.1", "JUnit"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void locksTechnicianCredentialAfterMaxFailedAttempts() {
        UUID techId = UUID.randomUUID();
        UserEntity activeTech = new UserEntity(
                techId,
                "+919000000011",
                null,
                "Active Tech",
                QuickFixRole.TECHNICIAN,
                AccountStatus.ACTIVE,
                null,
                null,
                false,
                NOW);
        TechnicianCredentialEntity cred = new TechnicianCredentialEntity(
                UUID.randomUUID(), techId, passwordEncoder.encode("TechPassword!1"), NOW);

        when(userRepository.findByPhoneE164("+919000000011")).thenReturn(Optional.of(activeTech));
        when(credentialRepository.findByUserId(techId)).thenReturn(Optional.of(cred));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> technicianAuthService.login(
                            new TechnicianLoginRequest("+919000000011", "WrongPass!1"), "127.0.0.1", "JUnit"))
                    .isInstanceOf(ApiException.class)
                    .extracting(ex -> ((ApiException) ex).getStatus())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        assertThat(cred.isLockedAt(NOW)).isTrue();
        ArgumentCaptor<AuditEventCommand> captor = ArgumentCaptor.forClass(AuditEventCommand.class);
        verify(auditService, org.mockito.Mockito.times(3)).record(captor.capture());
        assertThat(captor.getAllValues().get(2).action()).isEqualTo("TECHNICIAN_ACCOUNT_LOCKED");
    }
}
