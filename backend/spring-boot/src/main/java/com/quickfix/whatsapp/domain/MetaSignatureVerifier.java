package com.quickfix.whatsapp.domain;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Constant-time HMAC-SHA256 verifier for Meta WhatsApp {@code X-Hub-Signature-256} webhook headers
 * and constant-time equality helper for webhook subscription verify tokens.
 */
public final class MetaSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SIGNATURE_PREFIX = "sha256=";

    private MetaSignatureVerifier() {}

    public static boolean verifySignature(byte[] rawBody, String signatureHeader, String appSecret) {
        if (rawBody == null
                || signatureHeader == null
                || !signatureHeader.startsWith(SIGNATURE_PREFIX)
                || appSecret == null
                || appSecret.isBlank()) {
            return false;
        }
        String providedHex =
                signatureHeader.substring(SIGNATURE_PREFIX.length()).trim();
        if (providedHex.length() != 64) {
            return false;
        }
        String expectedHex = computeHmacSha256Hex(rawBody, appSecret);
        return MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                providedHex.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static String signPayload(byte[] rawBody, String appSecret) {
        return SIGNATURE_PREFIX + computeHmacSha256Hex(rawBody, appSecret);
    }

    public static boolean constantTimeEquals(String expected, String provided) {
        if (expected == null || expected.isBlank() || provided == null || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(String input) {
        if (input == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String computeHmacSha256Hex(byte[] payload, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(payload));
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256 signature", ex);
        }
    }
}
