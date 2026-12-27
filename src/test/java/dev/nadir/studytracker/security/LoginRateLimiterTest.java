package dev.nadir.studytracker.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginRateLimiterTest {

    @Test
    void blocksClientAfterReachingMaxAttemptsWithinWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-10T10:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(3, Duration.ofMinutes(15), clock);

        assertThat(limiter.isBlocked("192.0.2.10")).isFalse();
        limiter.recordFailure("192.0.2.10");
        limiter.recordFailure("192.0.2.10");
        assertThat(limiter.isBlocked("192.0.2.10")).isFalse();

        limiter.recordFailure("192.0.2.10");
        assertThat(limiter.isBlocked("192.0.2.10")).isTrue();
        assertThat(limiter.isBlocked("192.0.2.11")).isFalse();
    }

    @Test
    void unblocksClientAutomaticallyOnceWindowExpiresOrResetCalled() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-10T10:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(2, Duration.ofMinutes(15), clock);

        limiter.recordFailure("198.51.100.4");
        limiter.recordFailure("198.51.100.4");
        assertThat(limiter.isBlocked("198.51.100.4")).isTrue();

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));
        assertThat(limiter.isBlocked("198.51.100.4")).isFalse();

        limiter.recordFailure("198.51.100.4");
        limiter.recordFailure("198.51.100.4");
        assertThat(limiter.isBlocked("198.51.100.4")).isTrue();

        limiter.reset("198.51.100.4");
        assertThat(limiter.isBlocked("198.51.100.4")).isFalse();
    }

    @Test
    void rejectsInvalidConfigurationAndNormalizesBlankKeys() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-10T10:00:00Z"), ZoneOffset.UTC);

        assertThatThrownBy(() -> new LoginRateLimiter(0, Duration.ofMinutes(5), clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginRateLimiter(3, Duration.ZERO, clock))
                .isInstanceOf(IllegalArgumentException.class);

        LoginRateLimiter limiter = new LoginRateLimiter(1, Duration.ofMinutes(5), clock);
        limiter.recordFailure("   ");
        assertThat(limiter.isBlocked(null)).isTrue();
        assertThat(limiter.getWindowSeconds()).isEqualTo(300L);
    }

    @Test
    void doesNotFailOpenWhenTrackedKeyCapacityIsSaturated() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-10T10:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(2, Duration.ofMinutes(15), clock);

        for (int i = 0; i < 4100; i++) {
            limiter.recordFailure("198.18." + (i / 256) + "." + (i % 256));
            clock.advance(Duration.ofMillis(1));
        }

        String overflowIp = "203.0.113.250";
        limiter.recordFailure(overflowIp);
        limiter.recordFailure(overflowIp);
        assertThat(limiter.isBlocked(overflowIp)).isTrue();
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration delta) {
            this.current = this.current.plus(delta);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
