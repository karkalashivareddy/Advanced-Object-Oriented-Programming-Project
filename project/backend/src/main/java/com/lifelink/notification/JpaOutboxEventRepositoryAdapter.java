package com.lifelink.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaOutboxEventRepositoryAdapter implements OutboxEventRepository {
    private final JpaOutboxEventDataRepository repository;

    public JpaOutboxEventRepositoryAdapter(JpaOutboxEventDataRepository repository) {
        this.repository = repository;
    }

    @Override public OutboxEvent save(OutboxEvent event) { return repository.save(event); }
    @Override public Optional<OutboxEvent> findById(Long id) { return repository.findById(id); }
    @Override public Optional<OutboxEvent> findByEventId(String eventId) { return repository.findByEventId(eventId); }
    @Override public List<OutboxEvent> findDue(Instant now) { return repository.findDue(now); }
    @Override public List<OutboxEvent> claimDue(Instant now, Instant leaseUntil, int limit) {
        List<OutboxEvent> due = repository.findDue(now);
        return due.stream().limit(limit).peek(event -> {
            event.markProcessing(leaseUntil);
            repository.save(event);
        }).toList();
    }
    @Override public void deleteAll() { repository.deleteAll(); }
}
