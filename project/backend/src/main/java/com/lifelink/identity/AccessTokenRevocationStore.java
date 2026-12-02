package com.lifelink.identity;

import java.time.Instant;

public interface AccessTokenRevocationStore {
    void revoke(String tokenId, Instant expiresAt, Instant now);
    boolean isRevoked(String tokenId, Instant now);
}
