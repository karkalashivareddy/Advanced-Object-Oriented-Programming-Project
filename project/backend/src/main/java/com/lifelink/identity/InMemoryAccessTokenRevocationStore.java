package com.lifelink.identity;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class InMemoryAccessTokenRevocationStore implements AccessTokenRevocationStore {
    private final ConcurrentHashMap<String, Instant> expirations = new ConcurrentHashMap<>();

    @Override public void revoke(String tokenId, Instant expiresAt, Instant now) {
        if (tokenId == null || tokenId.isBlank() || expiresAt == null || !expiresAt.isAfter(now)) return;
        expirations.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
        expirations.put(tokenId, expiresAt);
    }

    @Override public boolean isRevoked(String tokenId, Instant now) {
        if (tokenId == null || tokenId.isBlank()) return true;
        Instant expiresAt = expirations.get(tokenId);
        if (expiresAt == null) return false;
        if (!expiresAt.isAfter(now)) {
            expirations.remove(tokenId, expiresAt);
            return false;
        }
        return true;
    }
}
