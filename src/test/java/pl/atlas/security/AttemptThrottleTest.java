package pl.atlas.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class AttemptThrottleTest {

    private final MutableClock clock = new MutableClock();
    private final AttemptThrottle throttle = new AttemptThrottle(clock);

    @Test
    void noLockoutInitially() {
        assertEquals(Duration.ZERO, throttle.remainingLockout());
    }

    @Test
    void delaySequenceGrowsAndCapsAtThirtySeconds() {
        throttle.recordFailure();
        assertEquals(Duration.ZERO, throttle.remainingLockout());
        throttle.recordFailure();
        assertEquals(Duration.ZERO, throttle.remainingLockout());
        throttle.recordFailure();
        assertEquals(Duration.ofSeconds(5), throttle.remainingLockout());
        throttle.recordFailure();
        assertEquals(Duration.ofSeconds(10), throttle.remainingLockout());
        throttle.recordFailure();
        assertEquals(Duration.ofSeconds(30), throttle.remainingLockout());
        throttle.recordFailure();
        assertEquals(Duration.ofSeconds(30), throttle.remainingLockout());
    }

    @Test
    void lockoutCountsDownWithClock() {
        failTimes(3);
        clock.advance(Duration.ofSeconds(2));
        assertEquals(Duration.ofSeconds(3), throttle.remainingLockout());
        clock.advance(Duration.ofSeconds(3));
        assertEquals(Duration.ZERO, throttle.remainingLockout());
        clock.advance(Duration.ofSeconds(10));
        assertEquals(Duration.ZERO, throttle.remainingLockout());
    }

    @Test
    void successResetsCounter() {
        failTimes(4);
        throttle.recordSuccess();
        assertEquals(Duration.ZERO, throttle.remainingLockout());
        failTimes(2);
        assertEquals(Duration.ZERO, throttle.remainingLockout());
        throttle.recordFailure();
        assertEquals(Duration.ofSeconds(5), throttle.remainingLockout());
    }

    private void failTimes(int n) {
        for (int i = 0; i < n; i++) {
            throttle.recordFailure();
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T08:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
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
            return now;
        }
    }
}
