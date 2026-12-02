package com.lifelink.notification;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface OutboxEventRepository {
    OutboxEvent save(OutboxEvent event);
    Optional<OutboxEvent> findById(Long id);
    Optional<OutboxEvent> findByEventId(String eventId);
    List<OutboxEvent> findDue(Instant now);
    List<OutboxEvent> claimDue(Instant now, Instant leaseUntil, int limit);
    void deleteAll();
}
