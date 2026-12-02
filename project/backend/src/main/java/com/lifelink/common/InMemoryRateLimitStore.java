package com.lifelink.common;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!mongodb")
public class InMemoryRateLimitStore implements RateLimitStore {
    private final ConcurrentHashMap<String, Counter> counters = new ConcurrentHashMap<>();

    @Override public boolean tryAcquire(String scope, String key, int limit, Duration window, Instant now) {
        String id = id(scope, key, window, now);
        Instant expiresAt = windowEnd(window, now);
        AtomicBoolean acquired = new AtomicBoolean();
        counters.compute(id, (ignored, current) -> {
            if (current == null || !current.expiresAt().isAfter(now)) {
                acquired.set(true);
                return new Counter(1, expiresAt);
            }
            if (current.count() < limit) {
                acquired.set(true);
                return new Counter(current.count() + 1, current.expiresAt());
            }
            return current;
        });
        if (counters.size() > 10_000) {
            counters.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        }
        return acquired.get();
    }

    @Override public void release(String scope, String key, Duration window, Instant now) {
        String id = id(scope, key, window, now);
        counters.computeIfPresent(id, (ignored, current) ->
                current.expiresAt().isAfter(now) && current.count() > 1
                        ? new Counter(current.count() - 1, current.expiresAt())
                        : current.expiresAt().isAfter(now) ? new Counter(0, current.expiresAt()) : null);
    }

    private static String id(String scope, String key, Duration window, Instant now) {
        long seconds = Math.max(1, window.toSeconds());
        return scope + "|" + key + "|" + Math.floorDiv(now.getEpochSecond(), seconds);
    }

    private static Instant windowEnd(Duration window, Instant now) {
        long seconds = Math.max(1, window.toSeconds());
        long start = Math.floorDiv(now.getEpochSecond(), seconds) * seconds;
        return Instant.ofEpochSecond(start + seconds);
    }

    private record Counter(int count, Instant expiresAt) {
    }
}
