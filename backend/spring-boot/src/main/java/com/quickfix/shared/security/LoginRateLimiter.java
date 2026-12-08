package com.quickfix.shared.security;

import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.error.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Thread-safe sliding-window rate limiter protecting authentication endpoints against brute-force
 * and credential-stuffing attacks.
 */
@Component
public class LoginRateLimiter {

    private final QuickFixAuthProperties authProperties;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> requestWindows = new ConcurrentHashMap<>();

    public LoginRateLimiter(QuickFixAuthProperties authProperties, Clock clock) {
        this.authProperties = authProperties;
        this.clock = clock;
    }

    public void checkAllowed(String key) {
        Instant now = Instant.now(clock);
        long windowSeconds = authProperties.loginRateLimitWindowSeconds();
        int maxRequests = authProperties.loginRateLimitMaxRequests();
        Instant cutoff = now.minusSeconds(windowSeconds);

        Deque<Instant> timestamps = requestWindows.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                Instant oldest = timestamps.peekFirst();
                long retryAfter = oldest == null
                        ? windowSeconds
                        : Math.max(1L, oldest.plusSeconds(windowSeconds).getEpochSecond() - now.getEpochSecond());
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RATE_LIMITED",
                        "Too many login attempts. Please try again later.",
                        retryAfter);
            }
            timestamps.addLast(now);
        }
    }

    public void resetAll() {
        requestWindows.clear();
    }
}
