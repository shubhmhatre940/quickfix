package com.quickfix.identity.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.AuthSessionEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.AuthSessionRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.config.QuickFixSecurityProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.ChannelTokenVerifier;
import com.quickfix.shared.security.QuickFixRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionTokenService implements ChannelTokenVerifier {

    private final SecretKey adminSigningKey;
    private final SecretKey technicianSigningKey;
    private final QuickFixAuthProperties authProperties;
    private final AuthSessionRepository authSessionRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public SessionTokenService(
            QuickFixSecurityProperties securityProperties,
            QuickFixAuthProperties authProperties,
            AuthSessionRepository authSessionRepository,
            UserRepository userRepository,
            AuditService auditService,
            Clock clock) {
        this.adminSigningKey =
                Keys.hmacShaKeyFor(securityProperties.adminTokenSecret().getBytes(StandardCharsets.UTF_8));
        this.technicianSigningKey =
                Keys.hmacShaKeyFor(securityProperties.technicianTokenSecret().getBytes(StandardCharsets.UTF_8));
        this.authProperties = authProperties;
        this.authSessionRepository = authSessionRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public IssuedSession issueNewSession(UserEntity user, AuthChannel channel, String clientIp, String userAgent) {
        return createSession(user, channel, UUID.randomUUID(), clientIp, userAgent);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public IssuedSession rotateRefreshToken(
            String rawRefreshToken, AuthChannel expectedChannel, String clientIp, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "MISSING_REFRESH_TOKEN", "Refresh token is required");
        }
        Instant now = Instant.now(clock);
        String tokenHash = sha256Hex(rawRefreshToken);
        AuthSessionEntity existing = authSessionRepository
                .findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Session is invalid or expired"));

        if (existing.getChannel() != expectedChannel) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "CHANNEL_MISMATCH", "Session is not valid for this channel");
        }

        if (existing.isRevoked()) {
            // RFC 9700 refresh token reuse detection: revoke the entire token family immediately
            authSessionRepository.revokeFamily(existing.getTokenFamilyId(), now);
            auditService.record(new AuditEventCommand(
                    existing.getUserId(),
                    expectedChannel.name(),
                    "REFRESH_TOKEN_REUSE_DETECTED",
                    "AUTH_SESSION_FAMILY",
                    existing.getTokenFamilyId().toString(),
                    null,
                    Map.of("revokedSessionId", existing.getId().toString()),
                    "Presented an already-revoked refresh token; revoked entire session family",
                    clientIp,
                    existing.getId()));
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "REFRESH_TOKEN_REUSED",
                    "Session revoked due to suspicious token reuse. Please sign in again.");
        }

        if (existing.isExpiredAt(now)) {
            existing.revoke(now, null);
            authSessionRepository.save(existing);
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "Session has expired. Please sign in again.");
        }

        UserEntity user = userRepository
                .findById(existing.getUserId())
                .orElseThrow(() ->
                        new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "Session is invalid or expired"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE || user.isLockedAt(now)) {
            authSessionRepository.revokeFamily(existing.getTokenFamilyId(), now);
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "ACCOUNT_INACTIVE", "Account is not active or is currently locked");
        }

        IssuedSession next = createSession(user, expectedChannel, existing.getTokenFamilyId(), clientIp, userAgent);
        existing.revoke(now, next.sessionId());
        authSessionRepository.save(existing);
        return next;
    }

    @Transactional
    public void revokeByRefreshToken(String rawRefreshToken, AuthChannel expectedChannel) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        Instant now = Instant.now(clock);
        authSessionRepository.findByRefreshTokenHash(sha256Hex(rawRefreshToken)).ifPresent(session -> {
            if (session.getChannel() == expectedChannel && !session.isRevoked()) {
                session.revoke(now, null);
                authSessionRepository.save(session);
            }
        });
    }

    @Override
    public Optional<AuthenticatedPrincipal> verifyAccessToken(String token, AuthChannel expectedChannel) {
        try {
            SecretKey key = expectedChannel == AuthChannel.ADMIN ? adminSigningKey : technicianSigningKey;
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> Date.from(Instant.now(clock)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String channelClaim = claims.get("channel", String.class);
            if (!expectedChannel.name().equals(channelClaim)) {
                return Optional.empty();
            }

            UUID userId = UUID.fromString(claims.getSubject());
            String displayName = claims.get("name", String.class);
            QuickFixRole role = QuickFixRole.valueOf(claims.get("role", String.class));
            UUID sessionId = UUID.fromString(claims.get("sid", String.class));

            if (expectedChannel == AuthChannel.ADMIN && !role.isAdminRole()) {
                return Optional.empty();
            }
            if (expectedChannel == AuthChannel.TECHNICIAN && role != QuickFixRole.TECHNICIAN) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedPrincipal(userId, displayName, role, expectedChannel, sessionId));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private IssuedSession createSession(
            UserEntity user, AuthChannel channel, UUID tokenFamilyId, String clientIp, String userAgent) {
        Instant now = Instant.now(clock);
        Duration accessTtl = channel == AuthChannel.ADMIN
                ? Duration.ofMinutes(authProperties.adminAccessTokenMinutes())
                : Duration.ofMinutes(authProperties.technicianAccessTokenMinutes());
        Duration refreshTtl = channel == AuthChannel.ADMIN
                ? Duration.ofHours(authProperties.adminRefreshTokenHours())
                : Duration.ofDays(authProperties.technicianRefreshTokenDays());

        UUID sessionId = UUID.randomUUID();
        String rawRefreshToken = generateRandomToken();
        String truncatedAgent = userAgent == null ? null : userAgent.substring(0, Math.min(userAgent.length(), 255));

        AuthSessionEntity sessionEntity = new AuthSessionEntity(
                sessionId,
                user.getId(),
                tokenFamilyId,
                channel,
                sha256Hex(rawRefreshToken),
                now.plus(refreshTtl),
                clientIp,
                truncatedAgent,
                now);
        authSessionRepository.save(sessionEntity);

        SecretKey key = channel == AuthChannel.ADMIN ? adminSigningKey : technicianSigningKey;
        String accessToken = Jwts.builder()
                .subject(user.getId().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTtl)))
                .claim("name", user.getDisplayName())
                .claim("role", user.getRole().name())
                .claim("channel", channel.name())
                .claim("sid", sessionId.toString())
                .signWith(key)
                .compact();

        return new IssuedSession(sessionId, accessToken, rawRefreshToken, user);
    }

    private String generateRandomToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public record IssuedSession(UUID sessionId, String accessToken, String refreshToken, UserEntity user) {}
}
