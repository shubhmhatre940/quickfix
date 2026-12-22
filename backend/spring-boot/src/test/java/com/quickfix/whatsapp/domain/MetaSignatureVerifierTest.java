package com.quickfix.whatsapp.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class MetaSignatureVerifierTest {

    @Test
    void verifiesValidHmacSha256SignatureAndRejectsTamperingOrMissingHeaders() {
        byte[] payload = "{\"object\":\"whatsapp_business_account\"}".getBytes(StandardCharsets.UTF_8);
        String secret = "super-secret-meta-app-secret";
        String validSig = MetaSignatureVerifier.signPayload(payload, secret);

        assertThat(MetaSignatureVerifier.verifySignature(payload, validSig, secret))
                .isTrue();
        assertThat(MetaSignatureVerifier.verifySignature(
                        payload, validSig.toUpperCase().replace("SHA256=", "sha256="), secret))
                .isTrue();

        byte[] tampered = "{\"object\":\"whatsapp_business_account\",\"x\":1}".getBytes(StandardCharsets.UTF_8);
        assertThat(MetaSignatureVerifier.verifySignature(tampered, validSig, secret))
                .isFalse();
        assertThat(MetaSignatureVerifier.verifySignature(payload, validSig, "wrong-secret"))
                .isFalse();
        assertThat(MetaSignatureVerifier.verifySignature(payload, null, secret)).isFalse();
        assertThat(MetaSignatureVerifier.verifySignature(payload, "invalid-prefix", secret))
                .isFalse();
        assertThat(MetaSignatureVerifier.verifySignature(payload, "sha256=deadbeef", secret))
                .isFalse();
        assertThat(MetaSignatureVerifier.verifySignature(payload, validSig, "")).isFalse();
    }

    @Test
    void performsConstantTimeVerifyTokenComparison() {
        assertThat(MetaSignatureVerifier.constantTimeEquals("verify-token-123", "verify-token-123"))
                .isTrue();
        assertThat(MetaSignatureVerifier.constantTimeEquals("verify-token-123", "verify-token-124"))
                .isFalse();
        assertThat(MetaSignatureVerifier.constantTimeEquals("verify-token-123", " verify-token-123"))
                .isFalse();
        assertThat(MetaSignatureVerifier.constantTimeEquals("verify-token-123", "verify-token-123 "))
                .isFalse();
        assertThat(MetaSignatureVerifier.constantTimeEquals("verify-token-123", " verify-token-123 "))
                .isFalse();
        assertThat(MetaSignatureVerifier.constantTimeEquals("", "")).isFalse();
        assertThat(MetaSignatureVerifier.constantTimeEquals("verify-token-123", null))
                .isFalse();
    }
}
