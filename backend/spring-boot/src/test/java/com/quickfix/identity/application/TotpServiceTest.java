package com.quickfix.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.shared.config.QuickFixSecurityProperties;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

    private static final String VALID_AES_256_KEY =
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    private static QuickFixSecurityProperties securityProperties(String base64Key) {
        return new QuickFixSecurityProperties(
                "admin-secret-at-least-32-chars-0001", "tech-secret-at-least-32-chars-0002", base64Key, false, "Lax");
    }

    @Test
    void matchesRfc6238Sha1TestVectors() {
        // RFC 6238 Appendix B test secret ASCII "12345678901234567890"
        String base32RfcSecret = TotpService.encodeBase32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

        TotpService at59 = new TotpService(
                securityProperties(VALID_AES_256_KEY), Clock.fixed(Instant.ofEpochSecond(59), ZoneOffset.UTC));
        assertThat(at59.generateCurrentCode(base32RfcSecret)).isEqualTo("287082");
        assertThat(at59.verifyCode(base32RfcSecret, "287082")).isTrue();

        TotpService at1111111109 = new TotpService(
                securityProperties(VALID_AES_256_KEY), Clock.fixed(Instant.ofEpochSecond(1111111109L), ZoneOffset.UTC));
        assertThat(at1111111109.generateCurrentCode(base32RfcSecret)).isEqualTo("081804");
        assertThat(at1111111109.verifyCode(base32RfcSecret, "081804")).isTrue();
    }

    @Test
    void acceptsOneStepClockSkewAndRejectsExpiredStep() {
        String secret = TotpService.encodeBase32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));
        TotpService t0 = new TotpService(
                securityProperties(VALID_AES_256_KEY), Clock.fixed(Instant.ofEpochSecond(300), ZoneOffset.UTC));
        String codeAtT0 = t0.generateCurrentCode(secret);

        TotpService plusOneStep = new TotpService(
                securityProperties(VALID_AES_256_KEY), Clock.fixed(Instant.ofEpochSecond(330), ZoneOffset.UTC));
        assertThat(plusOneStep.verifyCode(secret, codeAtT0)).isTrue();

        TotpService plusTwoSteps = new TotpService(
                securityProperties(VALID_AES_256_KEY), Clock.fixed(Instant.ofEpochSecond(360), ZoneOffset.UTC));
        assertThat(plusTwoSteps.verifyCode(secret, codeAtT0)).isFalse();
    }

    @Test
    void encryptsAndDecryptsTotpSecretWithAes256Gcm() {
        TotpService service = new TotpService(securityProperties(VALID_AES_256_KEY), Clock.systemUTC());
        String secret = service.generateBase32Secret();
        String encrypted1 = service.encryptSecret(secret);
        String encrypted2 = service.encryptSecret(secret);

        assertThat(encrypted1).isNotEqualTo(secret);
        assertThat(encrypted1).isNotEqualTo(encrypted2);
        assertThat(service.decryptSecret(encrypted1)).isEqualTo(secret);
        assertThat(service.decryptSecret(encrypted2)).isEqualTo(secret);
    }

    @Test
    void rejectsNon256BitEncryptionKeyAtStartup() {
        String shortKey = Base64.getEncoder().encodeToString("too-short".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> new TotpService(securityProperties(shortKey), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }
}
