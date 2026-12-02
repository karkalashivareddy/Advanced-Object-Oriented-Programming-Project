package com.lifelink.notification;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoOutboxEventDataRepository extends MongoRepository<OutboxEventDocument, Long> {
    Optional<OutboxEventDocument> findByEventId(String eventId);
}
