package com.quickfix.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.shared.error.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LoginRateLimiterTest {

    @Test
    void blocksExcessRequestsAndRecoversAfterWindowExpires() {
        AtomicReference<Instant> current = new AtomicReference<>(Instant.parse("2026-12-08T10:00:00Z"));
        Clock mutableClock = new Clock() {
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
                return current.get();
            }
        };

        QuickFixAuthProperties props =
                new QuickFixAuthProperties(15, 8, 15, 7, 5, 15, 2, 60, "QuickFix", false, "", "", "", "", "");
        LoginRateLimiter limiter = new LoginRateLimiter(props, mutableClock);

        limiter.checkAllowed("IP:127.0.0.1");
        limiter.checkAllowed("IP:127.0.0.1");

        assertThatThrownBy(() -> limiter.checkAllowed("IP:127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(apiEx.getRetryAfterSeconds()).isPositive();
                });

        current.set(current.get().plusSeconds(61));
        limiter.checkAllowed("IP:127.0.0.1");
    }
}
