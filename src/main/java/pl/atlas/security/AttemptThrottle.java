package pl.atlas.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * In-memory delay after consecutive failed PIN attempts: none for the 1st–2nd,
 * 5 s after the 3rd, 10 s after the 4th, 30 s after the 5th and every later one.
 */
public class AttemptThrottle {

    private final Clock clock;
    private int failures;
    private Instant lockedUntil;

    public AttemptThrottle(Clock clock) {
        this.clock = clock;
    }

    public void recordFailure() {
        failures++;
        lockedUntil = clock.instant().plus(delayFor(failures));
    }

    public void recordSuccess() {
        failures = 0;
        lockedUntil = null;
    }

    public Duration remainingLockout() {
        if (lockedUntil == null) {
            return Duration.ZERO;
        }
        Duration remaining = Duration.between(clock.instant(), lockedUntil);
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    private static Duration delayFor(int failures) {
        if (failures >= 5) {
            return Duration.ofSeconds(30);
        }
        if (failures == 4) {
            return Duration.ofSeconds(10);
        }
        if (failures == 3) {
            return Duration.ofSeconds(5);
        }
        return Duration.ZERO;
    }
}
