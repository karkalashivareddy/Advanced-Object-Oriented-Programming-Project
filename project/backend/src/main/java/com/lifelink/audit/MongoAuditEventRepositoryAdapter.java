package com.lifelink.audit;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoAuditEventRepositoryAdapter implements AuditEventRepository {
    private final MongoAuditEventDataRepository repository;
    private final MongoTemplate mongo;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    public MongoAuditEventRepositoryAdapter(MongoAuditEventDataRepository repository, MongoTemplate mongo,
                                            com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.mongo = mongo;
        this.sequences = sequences;
    }

    @Override public AuditEvent save(AuditEvent event) {
        if (event.getId() == null) {
            event.restoreMongoId(sequences.next(AuditEvent.class.getSimpleName()));
        }
        return repository.save(AuditEventDocument.fromDomain(event)).toDomain();
    }
    @Override public long count() { return repository.count(); }

    @Override public Page<AuditEvent> search(Long organizationId, Long actorId, String action,
                                              Instant from, Instant to, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        if (organizationId != null) filters.add(Criteria.where("organizationId").is(organizationId));
        if (actorId != null) filters.add(Criteria.where("actorId").is(actorId));
        if (action != null && !action.isBlank()) {
            filters.add(Criteria.where("action").regex(Pattern.quote(action), "i"));
        }
        if (from != null || to != null) {
            Criteria time = Criteria.where("occurredAt");
            if (from != null) time.gte(from);
            if (to != null) time.lte(to);
            filters.add(time);
        }
        Query query = new Query();
        if (!filters.isEmpty()) query.addCriteria(new Criteria().andOperator(filters));
        long count = mongo.count(query, AuditEventDocument.class);
        List<AuditEvent> content = mongo.find(query.with(pageable), AuditEventDocument.class)
                .stream().map(AuditEventDocument::toDomain).toList();
        return new PageImpl<>(content, pageable, count);
    }
}
