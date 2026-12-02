package com.lifelink.donor;

import com.lifelink.common.exception.RateLimitedException;
import com.lifelink.common.InMemoryRateLimitStore;
import com.lifelink.common.RateLimitStore;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Shared abuse guard for donor discovery queries. */
@Component
public class DonorSearchRateLimiter {
    private static final int MAX_SEARCHES = 20;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private final RateLimitStore rateLimitStore;

    public DonorSearchRateLimiter() {
        this(new InMemoryRateLimitStore());
    }

    @Autowired
    public DonorSearchRateLimiter(RateLimitStore rateLimitStore) {
        this.rateLimitStore = rateLimitStore;
    }

    public void check(Long actorId, Instant now) {
        if (actorId == null) throw new IllegalArgumentException("Authenticated actor is required");
        if (!rateLimitStore.tryAcquire("donor-discovery", actorId.toString(), MAX_SEARCHES, WINDOW, now)) {
            throw new RateLimitedException("Donor discovery search limit reached; try again shortly");
        }
    }
}
