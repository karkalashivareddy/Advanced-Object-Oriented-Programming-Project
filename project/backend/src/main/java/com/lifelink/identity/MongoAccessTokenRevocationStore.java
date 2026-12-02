package com.lifelink.identity;

import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoAccessTokenRevocationStore implements AccessTokenRevocationStore {
    private final MongoAccessTokenRevocationDataRepository repository;

    public MongoAccessTokenRevocationStore(MongoAccessTokenRevocationDataRepository repository) {
        this.repository = repository;
    }

    @Override public void revoke(String tokenId, Instant expiresAt, Instant now) {
        if (tokenId == null || tokenId.isBlank() || expiresAt == null || !expiresAt.isAfter(now)) return;
        repository.save(new AccessTokenRevocationDocument(tokenId, expiresAt));
    }

    @Override public boolean isRevoked(String tokenId, Instant now) {
        return tokenId != null && !tokenId.isBlank()
                && repository.existsByTokenIdAndExpiresAtAfter(tokenId, now);
    }
}
