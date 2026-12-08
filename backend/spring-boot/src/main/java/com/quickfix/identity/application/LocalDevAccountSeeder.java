package com.quickfix.identity.application;

import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.TechnicianCredentialEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.security.QuickFixRole;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Optional local-only synthetic account bootstrapper. Activates ONLY under the 'local' profile
 * when QUICKFIX_DEV_SEED_ENABLED=true and explicit env-provided credentials are supplied.
 */
@Component
@Profile("local")
public class LocalDevAccountSeeder implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocalDevAccountSeeder.class);

    private final QuickFixAuthProperties authProperties;
    private final UserRepository userRepository;
    private final TechnicianCredentialRepository credentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final Clock clock;

    public LocalDevAccountSeeder(
            QuickFixAuthProperties authProperties,
            UserRepository userRepository,
            TechnicianCredentialRepository credentialRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            Clock clock) {
        this.authProperties = authProperties;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!authProperties.devSeedEnabled()) {
            return;
        }
        Instant now = Instant.now(clock);
        seedLocalAdmin(now);
        seedLocalTechnician(now);
    }

    private void seedLocalAdmin(Instant now) {
        String email = authProperties.devSeedAdminEmail();
        String password = authProperties.devSeedAdminPassword();
        String totpSecret = authProperties.devSeedAdminTotpSecret();
        if (isBlank(email) || isBlank(password) || isBlank(totpSecret)) {
            return;
        }
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            return;
        }
        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                null,
                email.trim().toLowerCase(),
                "Local Test Super Admin",
                QuickFixRole.SUPER_ADMIN,
                AccountStatus.ACTIVE,
                passwordEncoder.encode(password),
                totpService.encryptSecret(totpSecret.trim()),
                true,
                now);
        userRepository.save(admin);
        LOGGER.info("Seeded local synthetic SUPER_ADMIN test account (TEST MODE)");
    }

    private void seedLocalTechnician(Instant now) {
        String phone = authProperties.devSeedTechPhone();
        String password = authProperties.devSeedTechPassword();
        if (isBlank(phone) || isBlank(password)) {
            return;
        }
        if (userRepository.findByPhoneE164(phone.trim()).isPresent()) {
            return;
        }
        UserEntity tech = new UserEntity(
                UUID.randomUUID(),
                phone.trim(),
                null,
                "Local Test Technician",
                QuickFixRole.TECHNICIAN,
                AccountStatus.ACTIVE,
                null,
                null,
                false,
                now);
        userRepository.save(tech);
        credentialRepository.save(
                new TechnicianCredentialEntity(UUID.randomUUID(), tech.getId(), passwordEncoder.encode(password), now));
        LOGGER.info("Seeded local synthetic TECHNICIAN test account (TEST MODE)");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
