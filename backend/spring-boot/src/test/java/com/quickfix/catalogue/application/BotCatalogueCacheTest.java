package com.quickfix.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.quickfix.catalogue.api.BotCataloguePageDto;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BotCatalogueCacheTest {

    @Test
    void cachesWithinTtlExpiresAfterTtlAndInvalidatesImmediately() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-01T10:00:00Z"));
        BotCatalogueCache cache = BotCatalogueCache.withTtl(clock, Duration.ofSeconds(60));
        AtomicInteger loads = new AtomicInteger(0);

        BotCataloguePageDto first = cache.getOrLoad("lang=en", v -> samplePage(v, loads.incrementAndGet(), clock));
        BotCataloguePageDto second = cache.getOrLoad("lang=en", v -> samplePage(v, loads.incrementAndGet(), clock));
        assertThat(loads.get()).isEqualTo(1);
        assertThat(first.cacheVersion()).isEqualTo(second.cacheVersion());
        assertThat(cache.getHits()).isEqualTo(1);

        // Invalidate immediately -> must reload before TTL expires and bump cacheVersion
        cache.invalidateAll();
        BotCataloguePageDto afterInvalidation =
                cache.getOrLoad("lang=en", v -> samplePage(v, loads.incrementAndGet(), clock));
        assertThat(loads.get()).isEqualTo(2);
        assertThat(afterInvalidation.cacheVersion()).isGreaterThan(first.cacheVersion());

        // Advance past TTL -> must reload
        clock.advance(Duration.ofSeconds(61));
        cache.getOrLoad("lang=en", v -> samplePage(v, loads.incrementAndGet(), clock));
        assertThat(loads.get()).isEqualTo(3);
    }

    private BotCataloguePageDto samplePage(long version, int count, Clock clock) {
        return new BotCataloguePageDto("en", 0, 10, count, 1, version, Instant.now(clock), List.of());
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
