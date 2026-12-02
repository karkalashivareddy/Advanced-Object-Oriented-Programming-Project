package com.lifelink.identity;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoLoginAttemptDataRepository extends MongoRepository<LoginAttemptDocument, Long> {
    Optional<LoginAttemptDocument> findByEmail(String email);
}
