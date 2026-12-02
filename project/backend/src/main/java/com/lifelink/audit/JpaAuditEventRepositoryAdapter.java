package com.lifelink.audit;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaAuditEventRepositoryAdapter implements AuditEventRepository {
    private final JpaAuditEventDataRepository repository;

    public JpaAuditEventRepositoryAdapter(JpaAuditEventDataRepository repository) {
        this.repository = repository;
    }

    @Override public AuditEvent save(AuditEvent event) { return repository.save(event); }
    @Override public long count() { return repository.count(); }

    @Override public Page<AuditEvent> search(Long organizationId, Long actorId, String action,
                                              Instant from, Instant to, Pageable pageable) {
        Specification<AuditEvent> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (organizationId != null) predicates.add(builder.equal(root.get("organizationId"), organizationId));
            if (actorId != null) predicates.add(builder.equal(root.get("actorId"), actorId));
            if (action != null && !action.isBlank()) {
                predicates.add(builder.like(builder.lower(root.get("action")),
                        "%" + action.toLowerCase(Locale.ROOT) + "%"));
            }
            if (from != null) predicates.add(builder.greaterThanOrEqualTo(root.get("occurredAt"), from));
            if (to != null) predicates.add(builder.lessThanOrEqualTo(root.get("occurredAt"), to));
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return repository.findAll(specification, pageable);
    }
}
