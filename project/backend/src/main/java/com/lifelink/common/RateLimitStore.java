package com.lifelink.common;

import java.time.Duration;
import java.time.Instant;

public interface RateLimitStore {
    boolean tryAcquire(String scope, String key, int limit, Duration window, Instant now);
    void release(String scope, String key, Duration window, Instant now);
}
