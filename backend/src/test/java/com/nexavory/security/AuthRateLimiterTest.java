package com.nexavory.security;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class AuthRateLimiterTest {
    private final AtomicLong clock = new AtomicLong();
    private final AuthRateLimiter limiter = new AuthRateLimiter(2, 60, clock::get);

    @Test void rejectsAfterLimit() {
        assertTrue(limiter.allow("a", 2));
        assertTrue(limiter.allow("a", 2));
        assertFalse(limiter.allow("a", 2));
    }
    @Test void resetsAfterWindow() {
        assertTrue(limiter.allow("a", 1));
        clock.set(59);
        assertFalse(limiter.allow("a", 1));
        clock.set(60);
        assertTrue(limiter.allow("a", 1));
    }
    @Test void independentKeys() {
        assertTrue(limiter.allow("a", 1));
        assertTrue(limiter.allow("b", 1));
        assertFalse(limiter.allow("a", 1));
    }
    @Test void boundedCapacityRecovers() {
        assertTrue(limiter.allow("a", 1));
        assertTrue(limiter.allow("b", 1));
        assertFalse(limiter.allow("c", 1));
        clock.set(60);
        assertTrue(limiter.allow("c", 1));
    }
}
