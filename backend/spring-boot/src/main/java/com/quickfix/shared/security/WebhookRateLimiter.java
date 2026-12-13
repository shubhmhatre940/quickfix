package com.quickfix.shared.security;

import com.quickfix.shared.config.QuickFixWebhookRateLimitProperties;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Sliding-window rate limiter protecting WhatsApp webhook endpoints against bursts and abuse.
 */
@Component
public class WebhookRateLimiter {

    private final int maxRequests;
    private final int windowSeconds;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public WebhookRateLimiter(QuickFixWebhookRateLimitProperties properties) {
        this.maxRequests = properties.maxRequests();
        this.windowSeconds = properties.windowSeconds();
    }

    public boolean tryConsume(String key) {
        long now = Instant.now().getEpochSecond();
        long cutoff = now - windowSeconds;
        Deque<Long> timestamps = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    public int retryAfterSeconds() {
        return windowSeconds;
    }

    public void resetAll() {
        buckets.clear();
    }
}
