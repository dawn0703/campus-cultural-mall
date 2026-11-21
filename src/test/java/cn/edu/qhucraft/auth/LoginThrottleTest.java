package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.common.DomainException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginThrottleTest {

    private static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant start) { this.now = start; }
        void advance(Duration d) { this.now = this.now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void allowsUpToTenThenRejects() {
        MutableClock clock = new MutableClock(Instant.parse("2024-01-01T00:00:00Z"));
        LoginThrottle throttle = new LoginThrottle(clock);
        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> throttle.check("1.2.3.4"));
        }
        DomainException ex = assertThrows(DomainException.class, () -> throttle.check("1.2.3.4"));
        assertEquals("TOO_MANY_REQUESTS", ex.getCode());
    }

    @Test
    void windowExpires() {
        MutableClock clock = new MutableClock(Instant.parse("2024-01-01T00:00:00Z"));
        LoginThrottle throttle = new LoginThrottle(clock);
        for (int i = 0; i < 10; i++) {
            throttle.check("5.6.7.8");
        }
        assertThrows(DomainException.class, () -> throttle.check("5.6.7.8"));
        clock.advance(Duration.ofMinutes(1));
        assertDoesNotThrow(() -> throttle.check("5.6.7.8"));
    }

    @Test
    void separateIpsIndependent() {
        MutableClock clock = new MutableClock(Instant.parse("2024-01-01T00:00:00Z"));
        LoginThrottle throttle = new LoginThrottle(clock);
        for (int i = 0; i < 10; i++) {
            throttle.check("9.9.9.9");
        }
        assertDoesNotThrow(() -> throttle.check("8.8.8.8"));
    }
}
