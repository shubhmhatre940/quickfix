package com.quickfix.catalogue.application;

import com.quickfix.catalogue.api.BotCataloguePageDto;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongFunction;
import org.springframework.stereotype.Component;

@Component
public class BotCatalogueCache {

    private static final Duration DEFAULT_TTL = Duration.ofSeconds(60);

    private final Clock clock;
    private final Duration ttl;
    private final ConcurrentHashMap<String, CacheEntry> entries = new ConcurrentHashMap<>();
    private final AtomicLong version = new AtomicLong(1);
    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);

    public BotCatalogueCache(Clock clock) {
        this.clock = clock;
        this.ttl = DEFAULT_TTL;
    }

    private BotCatalogueCache(Clock clock, Duration ttl) {
        this.clock = clock;
        this.ttl = ttl;
    }

    public static BotCatalogueCache withTtl(Clock clock, Duration ttl) {
        return new BotCatalogueCache(clock, ttl);
    }

    public BotCataloguePageDto getOrLoad(String key, LongFunction<BotCataloguePageDto> loader) {
        Instant now = Instant.now(clock);
        CacheEntry existing = entries.get(key);
        if (existing != null && existing.expiresAt().isAfter(now)) {
            hits.incrementAndGet();
            return existing.payload();
        }
        misses.incrementAndGet();
        long currentVersion = version.get();
        BotCataloguePageDto loaded = loader.apply(currentVersion);
        if (version.get() == currentVersion) {
            entries.put(key, new CacheEntry(loaded, now.plus(ttl)));
        }
        return loaded;
    }

    public void invalidateAll() {
        version.incrementAndGet();
        entries.clear();
    }

    public long getVersion() {
        return version.get();
    }

    public long getHits() {
        return hits.get();
    }

    public long getMisses() {
        return misses.get();
    }

    private record CacheEntry(BotCataloguePageDto payload, Instant expiresAt) {}
}
