package com.lifelink.identity;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoRefreshTokenDataRepository extends MongoRepository<RefreshTokenDocument, Long> {
    Optional<RefreshTokenDocument> findByTokenHash(String tokenHash);
    List<RefreshTokenDocument> findByUserId(Long userId);
}
