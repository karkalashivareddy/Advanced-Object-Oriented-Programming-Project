package com.lifelink.notification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoOutboxEventRepositoryAdapter implements OutboxEventRepository {
    private final MongoOutboxEventDataRepository repository;
    private final MongoTemplate mongo;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    public MongoOutboxEventRepositoryAdapter(MongoOutboxEventDataRepository repository,
                                             MongoTemplate mongo,
                                             com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.mongo = mongo;
        this.sequences = sequences;
    }

    @Override public OutboxEvent save(OutboxEvent event) {
        boolean isNew = event.getId() == null;
        if (isNew) {
            event.assignMongoGeneratedId(sequences.next(OutboxEvent.class.getSimpleName()));
        }
        event.prepareMongoPersistence(Instant.now());
        try {
            return repository.save(OutboxEventDocument.fromDomain(event, isNew)).toDomain();
        } catch (DuplicateKeyException duplicateEvent) {
            OutboxEventDocument existing = repository.findByEventId(event.getEventId())
                    .orElseThrow(() -> duplicateEvent);
            if (!existing.toDomain().getTopic().equals(event.getTopic())
                    || !existing.toDomain().getPayload().equals(event.getPayload())) {
                throw new IllegalStateException("Outbox event identifier was reused with different content");
            }
            return existing.toDomain();
        }
    }

    @Override public Optional<OutboxEvent> findById(Long id) {
        return repository.findById(id).map(OutboxEventDocument::toDomain);
    }

    @Override public Optional<OutboxEvent> findByEventId(String eventId) {
        return repository.findByEventId(eventId).map(OutboxEventDocument::toDomain);
    }

    @Override public List<OutboxEvent> findDue(Instant now) {
        Criteria due = dueCriteria(now);
        return mongo.find(Query.query(due).with(Sort.by(Sort.Direction.ASC, "nextAttemptAt")),
                OutboxEventDocument.class).stream().map(OutboxEventDocument::toDomain).toList();
    }

    @Override public List<OutboxEvent> claimDue(Instant now, Instant leaseUntil, int limit) {
        if (limit < 1) return List.of();
        List<OutboxEvent> claimed = new ArrayList<>();
        for (int count = 0; count < limit; count++) {
            Query query = Query.query(dueCriteria(now))
                    .with(Sort.by(Sort.Direction.ASC, "nextAttemptAt"));
            OutboxEventDocument document = mongo.findAndModify(query,
                    new Update().set("status", OutboxEvent.Status.PROCESSING)
                            .set("leaseUntil", leaseUntil).set("updatedAt", now),
                    FindAndModifyOptions.options().returnNew(true), OutboxEventDocument.class);
            if (document == null) break;
            claimed.add(document.toDomain());
        }
        return claimed;
    }

    @Override public void deleteAll() { repository.deleteAll(); }

    private Criteria dueCriteria(Instant now) {
        Criteria pending = new Criteria().andOperator(
                Criteria.where("status").is(OutboxEvent.Status.PENDING),
                Criteria.where("nextAttemptAt").lte(now));
        Criteria expiredLease = new Criteria().orOperator(
                Criteria.where("leaseUntil").lte(now),
                Criteria.where("leaseUntil").exists(false));
        Criteria processing = new Criteria().andOperator(
                Criteria.where("status").is(OutboxEvent.Status.PROCESSING), expiredLease);
        return new Criteria().orOperator(pending, processing);
    }
}
