package com.quickfix.tracking.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.booking.api.BookingDispatchPort;
import com.quickfix.booking.api.BookingDispatchView;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.OnlineTechnicianPresenceDto;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.shared.application.RuntimeStatusService;
import com.quickfix.shared.config.QuickFixTrackingProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.events.BookingCancelledEvent;
import com.quickfix.technician.api.TechnicianDispatchLookupService;
import com.quickfix.technician.api.TechnicianTrackingSummaryDto;
import com.quickfix.tracking.api.CustomerTrackingLocationStatus;
import com.quickfix.tracking.api.CustomerTrackingService;
import com.quickfix.tracking.api.CustomerTrackingViewDto;
import com.quickfix.tracking.api.IssuedTrackingTokenDto;
import com.quickfix.tracking.api.LocationValidationRules;
import com.quickfix.tracking.api.VerifiedTrackingTokenDto;
import com.quickfix.tracking.domain.CustomerTrackingMessageFormatter;
import com.quickfix.tracking.domain.CustomerTrackingTokenEntity;
import com.quickfix.tracking.repository.CustomerTrackingTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues, verifies, and revokes short-lived, unguessable, single-booking HMAC-SHA256 tracking
 * tokens. Stores only SHA-256 hashes at rest so raw tokens are never persisted or exposed to
 * read-only roles, and immediately revokes tokens when bookings are cancelled, reassigned, or ended.
 */
@Service
public class CustomerTrackingTokenService implements CustomerTrackingService {

    private static final String HMAC_ALG = "HmacSHA256";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    // Conservative dense-urban speed bounds (km/h) for non-guaranteed ETA range when GPS is LIVE
    private static final double MIN_URBAN_SPEED_M_PER_MIN = 200.0; // ~12 km/h heavy traffic
    private static final double MAX_URBAN_SPEED_M_PER_MIN = 400.0; // ~24 km/h moderate traffic

    private final CustomerTrackingTokenRepository tokenRepository;
    private final QuickFixTrackingProperties trackingProperties;
    private final BookingDispatchPort bookingDispatchPort;
    private final PresenceStateService presenceStateService;
    private final TechnicianDispatchLookupService technicianLookupService;
    private final OperationalPolicyLookupService policyLookupService;
    private final RuntimeStatusService runtimeStatusService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @SuppressWarnings("checkstyle:ParameterNumber")
    public CustomerTrackingTokenService(
            CustomerTrackingTokenRepository tokenRepository,
            QuickFixTrackingProperties trackingProperties,
            BookingDispatchPort bookingDispatchPort,
            PresenceStateService presenceStateService,
            TechnicianDispatchLookupService technicianLookupService,
            OperationalPolicyLookupService policyLookupService,
            RuntimeStatusService runtimeStatusService,
            AuditService auditService,
            ObjectMapper objectMapper,
            Clock clock) {
        this.tokenRepository = tokenRepository;
        this.trackingProperties = trackingProperties;
        this.bookingDispatchPort = bookingDispatchPort;
        this.presenceStateService = presenceStateService;
        this.technicianLookupService = technicianLookupService;
        this.policyLookupService = policyLookupService;
        this.runtimeStatusService = runtimeStatusService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public IssuedTrackingTokenDto issueTokenForBooking(UUID serviceRequestId, Instant now) {
        Instant issuedAt = now != null ? now : Instant.now(clock);
        revokeTokensForBooking(serviceRequestId, "SUPERSEDED_BY_NEW_TOKEN", issuedAt);

        UUID tokenId = UUID.randomUUID();
        Instant expiresAt = issuedAt.plus(Duration.ofMinutes(trackingProperties.tokenTtlMinutes()));
        byte[] nonceBytes = new byte[16];
        SECURE_RANDOM.nextBytes(nonceBytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes);

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("tid", tokenId.toString());
        claims.put("rid", serviceRequestId.toString());
        claims.put("exp", expiresAt.getEpochSecond());
        claims.put("n", nonce);

        String payloadB64 = encodeClaims(claims);
        String signatureB64 = sign(payloadB64);
        String rawToken = payloadB64 + "." + signatureB64;
        String tokenHash = sha256Hex(rawToken);

        tokenRepository.save(
                new CustomerTrackingTokenEntity(tokenId, serviceRequestId, tokenHash, issuedAt, expiresAt));

        String baseUrl = stripTrailingSlash(trackingProperties.baseUrl());
        String trackingUrl = baseUrl + "/track/" + rawToken;
        return new IssuedTrackingTokenDto(tokenId, serviceRequestId, rawToken, trackingUrl, expiresAt);
    }

    @Override
    @Transactional
    public void revokeTokensForBooking(UUID serviceRequestId, String reason, Instant now) {
        if (serviceRequestId == null) {
            return;
        }
        Instant effectiveNow = now != null ? now : Instant.now(clock);
        List<CustomerTrackingTokenEntity> active =
                tokenRepository.findByServiceRequestIdAndRevokedAtIsNull(serviceRequestId);
        for (CustomerTrackingTokenEntity token : active) {
            token.revoke(reason, effectiveNow);
            tokenRepository.save(token);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public VerifiedTrackingTokenDto verifyToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_MISSING", "Tracking token is required");
        }
        String trimmed = rawToken.trim();
        int dot = trimmed.indexOf('.');
        if (dot <= 0 || dot >= trimmed.length() - 1 || trimmed.indexOf('.', dot + 1) >= 0) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_INVALID", "Tracking token is invalid");
        }
        String payloadB64 = trimmed.substring(0, dot);
        String providedSig = trimmed.substring(dot + 1);
        String expectedSig = sign(payloadB64);
        if (!MessageDigest.isEqual(
                providedSig.getBytes(StandardCharsets.UTF_8), expectedSig.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_INVALID", "Tracking token is invalid");
        }

        JsonNode claims = decodeClaims(payloadB64);
        UUID claimedRequestId = parseUuidClaim(claims, "rid");
        long expEpoch = claims.path("exp").asLong(0L);
        Instant now = Instant.now(clock);
        if (expEpoch <= now.getEpochSecond()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_EXPIRED", "Tracking link has expired");
        }

        String hash = sha256Hex(trimmed);
        CustomerTrackingTokenEntity stored = tokenRepository
                .findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_INVALID", "Tracking token is not recognized"));

        if (!stored.getServiceRequestId().equals(claimedRequestId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "TRACKING_TOKEN_BOOKING_MISMATCH", "Tracking token does not match booking");
        }
        if (stored.isRevoked()) {
            throw new ApiException(
                    HttpStatus.GONE,
                    "TRACKING_TOKEN_REVOKED",
                    "Tracking has closed because this booking ended or was reassigned");
        }
        if (stored.isExpired(now)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_EXPIRED", "Tracking link has expired");
        }
        return new VerifiedTrackingTokenDto(stored.getId(), stored.getServiceRequestId(), stored.getExpiresAt());
    }

    @Override
    @Transactional(readOnly = true)
    public VerifiedTrackingTokenDto verifyTokenForBooking(String rawToken, UUID expectedBookingId) {
        VerifiedTrackingTokenDto verified = verifyToken(rawToken);
        if (expectedBookingId == null || !verified.serviceRequestId().equals(expectedBookingId)) {
            auditService.record(new AuditEventCommand(
                    null,
                    "TRACKING_TOKEN",
                    "TRACKING_CROSS_BOOKING_DENIED",
                    "SERVICE_REQUEST",
                    expectedBookingId != null ? expectedBookingId.toString() : "unknown",
                    null,
                    Map.of("tokenBookingId", verified.serviceRequestId().toString()),
                    "Denied cross-booking tracking access attempt",
                    "tracking",
                    null));
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "TRACKING_CROSS_BOOKING_DENIED",
                    "Tracking token is scoped to a different booking");
        }
        return verified;
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerTrackingViewDto getCustomerTrackingView(String rawToken, String preferredLang) {
        VerifiedTrackingTokenDto verified = verifyToken(rawToken);
        BookingDispatchView booking = bookingDispatchPort
                .findRequestView(verified.serviceRequestId())
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking request not found"));

        if (booking.status() == BookingStatus.CANCELLED || booking.status() == BookingStatus.COMPLETED) {
            throw new ApiException(
                    HttpStatus.GONE, "TRACKING_CLOSED", "Tracking is closed for cancelled or completed bookings");
        }

        Instant now = Instant.now(clock);
        TrackingPresencePolicyView trackingPolicy = policyLookupService.resolveTrackingPresencePolicy(now);
        String lang = (preferredLang != null && !preferredLang.isBlank()) ? preferredLang : booking.preferredLanguage();

        return buildTrackingView(booking, trackingPolicy, lang, now);
    }

    public CustomerTrackingViewDto buildTrackingViewForBroadcast(BookingDispatchView booking, Instant now) {
        TrackingPresencePolicyView trackingPolicy = policyLookupService.resolveTrackingPresencePolicy(now);
        return buildTrackingView(booking, trackingPolicy, booking.preferredLanguage(), now);
    }

    @EventListener
    @Transactional
    public void onBookingCancelled(BookingCancelledEvent event) {
        revokeTokensForBooking(event.serviceRequestId(), "BOOKING_CANCELLED", event.cancelledAt());
    }

    private CustomerTrackingViewDto buildTrackingView(
            BookingDispatchView booking, TrackingPresencePolicyView trackingPolicy, String lang, Instant now) {
        String techFirstName = null;
        CustomerTrackingLocationStatus locStatus = CustomerTrackingLocationStatus.UNAVAILABLE;
        Double techLat = null;
        Double techLng = null;
        Float accuracyM = null;
        Instant lastUpdatedAt = null;
        Long minutesSinceUpdate = null;

        if (booking.assignedTechnicianId() != null) {
            techFirstName = technicianLookupService
                    .findTechnicianSummary(booking.assignedTechnicianId())
                    .map(TechnicianTrackingSummaryDto::firstName)
                    .orElse("Technician");

            Optional<OnlineTechnicianPresenceDto> presenceOpt =
                    presenceStateService.getTechnicianLiveSnapshot(booking.assignedTechnicianId());
            if (presenceOpt.isPresent()) {
                OnlineTechnicianPresenceDto p = presenceOpt.get();
                techLat = p.latitude();
                techLng = p.longitude();
                accuracyM = p.accuracyM();
                lastUpdatedAt = p.locationAt();
                if (lastUpdatedAt != null) {
                    long secs =
                            Math.max(0L, Duration.between(lastUpdatedAt, now).getSeconds());
                    minutesSinceUpdate = Math.max(1L, (secs + 30L) / 60L);
                }
                locStatus = resolveCustomerLocationStatus(p, trackingPolicy, now);
            }
        }

        CustomerTrackingMessageFormatter.FormattedStatusMessage formatted =
                CustomerTrackingMessageFormatter.format(lang, booking.status().name(), locStatus, minutesSinceUpdate);

        // Reliable ETA range is computed ONLY when GPS is genuinely LIVE (never DEGRADED/STALE/OFFLINE)
        // and accuracy is within the configured non-degraded threshold. Never promises exact arrival time.
        boolean etaReliable = false;
        Integer etaMin = null;
        Integer etaMax = null;
        if (locStatus == CustomerTrackingLocationStatus.LIVE
                && (booking.status() == BookingStatus.EN_ROUTE || booking.status() == BookingStatus.ASSIGNED)
                && techLat != null
                && techLng != null
                && booking.latitude() != null
                && booking.longitude() != null
                && accuracyM != null
                && accuracyM <= trackingPolicy.degradedAccuracyMeters()) {
            double meters = LocationValidationRules.haversineDistanceMeters(
                    techLat, techLng, booking.latitude(), booking.longitude());
            int minMins = Math.max(2, (int) Math.floor(meters / MAX_URBAN_SPEED_M_PER_MIN));
            int maxMins = Math.max(minMins + 3, (int) Math.ceil(meters / MIN_URBAN_SPEED_M_PER_MIN));
            etaReliable = true;
            etaMin = minMins;
            etaMax = maxMins;
        }

        boolean testMode = runtimeStatusService.getRuntimeStatus().testModeBannerEnabled();

        return new CustomerTrackingViewDto(
                booking.id(),
                booking.bookingCode(),
                booking.serviceName(),
                booking.status().name(),
                techFirstName,
                locStatus,
                formatted.message(),
                formatted.key(),
                formatted.language(),
                formatted.translationNeedsReview(),
                techLat,
                techLng,
                accuracyM,
                lastUpdatedAt,
                minutesSinceUpdate,
                booking.latitude(),
                booking.longitude(),
                booking.localitySummary(),
                etaReliable,
                etaMin,
                etaMax,
                "/topic/booking/" + booking.id() + "/technician-location",
                testMode);
    }

    private CustomerTrackingLocationStatus resolveCustomerLocationStatus(
            OnlineTechnicianPresenceDto p, TrackingPresencePolicyView policy, Instant now) {
        if (!p.online()) {
            return CustomerTrackingLocationStatus.OFFLINE;
        }
        if (p.locationState() == LocationState.PERMISSION_DENIED
                || p.locationState() == LocationState.GPS_UNAVAILABLE
                || p.locationAt() == null
                || p.latitude() == null
                || p.longitude() == null) {
            return CustomerTrackingLocationStatus.UNAVAILABLE;
        }
        long ageSeconds = Duration.between(p.locationAt(), now).getSeconds();
        if (p.stale() || p.locationState() == LocationState.STALE || ageSeconds > policy.staleThresholdSeconds()) {
            return CustomerTrackingLocationStatus.STALE;
        }
        if (p.locationState() == LocationState.DEGRADED
                || (p.accuracyM() != null && p.accuracyM() > policy.degradedAccuracyMeters())) {
            return CustomerTrackingLocationStatus.DEGRADED;
        }
        return CustomerTrackingLocationStatus.LIVE;
    }

    private String encodeClaims(Map<String, Object> claims) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(claims);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encode tracking token claims", ex);
        }
    }

    private JsonNode decodeClaims(String payloadB64) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(payloadB64);
            return objectMapper.readTree(decoded);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_INVALID", "Tracking token is malformed");
        }
    }

    private UUID parseUuidClaim(JsonNode claims, String field) {
        try {
            return UUID.fromString(claims.path(field).asText(""));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TRACKING_TOKEN_INVALID", "Tracking token is invalid");
        }
    }

    private String sign(String payloadB64) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(trackingProperties.tokenSecret().getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            byte[] sig = mac.doFinal(payloadB64.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private String stripTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
