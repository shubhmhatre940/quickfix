package com.quickfix.shared.security;

import com.quickfix.shared.config.QuickFixLocationRateLimitProperties;
import com.quickfix.shared.error.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class LocationRateLimiter {

    private final QuickFixLocationRateLimitProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public LocationRateLimiter(QuickFixLocationRateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public void checkAllowed(String key) {
        long nowSeconds = Instant.now(clock).getEpochSecond();
        long windowStart = nowSeconds - properties.windowSeconds();
        Deque<Long> deque = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= windowStart) {
                deque.pollFirst();
            }
            if (deque.size() >= properties.maxRequests()) {
                long oldest = deque.peekFirst() != null ? deque.peekFirst() : nowSeconds;
                long retryAfter = Math.max(1L, properties.windowSeconds() - (nowSeconds - oldest));
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "LOCATION_RATE_LIMITED",
                        "Too many location updates; slow down and respect configured update interval",
                        retryAfter);
            }
            deque.addLast(nowSeconds);
        }
    }

    public void resetAll() {
        buckets.clear();
    }
}
