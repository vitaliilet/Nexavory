package com.nexavory.security;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Bounded, single-instance fixed-window limiter. */
final class AuthRateLimiter {
    private record Window(long start, int count) {}
    private final Map<String, Window> windows = new HashMap<>();
    private final int capacity;
    private final long duration;
    private final LongSupplier clock;
    private long lastCleanup;

    AuthRateLimiter(int capacity, long duration, LongSupplier clock) {
        this.capacity = capacity;
        this.duration = duration;
        this.clock = clock;
        this.lastCleanup = clock.getAsLong();
    }

    synchronized boolean allow(String key, int limit) {
        long now = clock.getAsLong();
        if (now - lastCleanup >= duration || windows.size() >= capacity) {
            windows.entrySet().removeIf(e -> now - e.getValue().start() >= duration);
            lastCleanup = now;
        }
        Window w = windows.get(key);
        if (w == null || now - w.start() >= duration) {
            if (w == null && windows.size() >= capacity) return false;
            windows.put(key, new Window(now, 1));
            return true;
        }
        if (w.count() >= limit) return false;
        windows.put(key, new Window(w.start(), w.count() + 1));
        return true;
    }
}
