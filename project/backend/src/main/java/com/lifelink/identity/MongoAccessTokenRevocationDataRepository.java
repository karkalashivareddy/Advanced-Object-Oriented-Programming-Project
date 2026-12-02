package com.lifelink.identity;

import java.time.Instant;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoAccessTokenRevocationDataRepository
        extends MongoRepository<AccessTokenRevocationDocument, String> {
    boolean existsByTokenIdAndExpiresAtAfter(String tokenId, Instant now);
}
