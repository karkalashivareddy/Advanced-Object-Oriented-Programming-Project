package com.lifelink.dispatch;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.ArrayList;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaDispatchRepositoryAdapter implements DispatchRepository {
    private final JpaDispatchDataRepository repository;
    JpaDispatchRepositoryAdapter(JpaDispatchDataRepository repository) { this.repository = repository; }
    @Override public Optional<Dispatch> findById(Long id) { return repository.findById(id); }
    @Override public List<Dispatch> findAll() { return repository.findAll(); }
    @Override public Page<Dispatch> findPageByOrganizations(Collection<Long> organizationIds, Dispatch.Status status,
            Long organizationId, Long reservationId, Long requestId, String search, Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return repository.findAll(criteria(organizationIds, status, organizationId, reservationId, requestId, search), pageable);
    }
    @Override public Page<Dispatch> findPageUnscoped(Dispatch.Status status, Long organizationId,
            Long reservationId, Long requestId, String search, Pageable pageable) {
        return repository.findAll(criteria(null, status, organizationId, reservationId, requestId, search), pageable);
    }
    private Specification<Dispatch> criteria(Collection<Long> organizationIds, Dispatch.Status status,
            Long organizationId, Long reservationId, Long requestId, String search) {
        return (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (organizationIds != null) predicates.add(root.get("organization").get("id").in(organizationIds));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (organizationId != null) predicates.add(cb.equal(root.get("organization").get("id"), organizationId));
            if (reservationId != null) predicates.add(cb.equal(root.get("reservation").get("id"), reservationId));
            if (requestId != null) predicates.add(cb.equal(root.get("request").get("id"), requestId));
            if (search != null && !search.isBlank()) {
                String value = "%" + search.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\")
                        .replace("%", "\\%").replace("_", "\\_") + "%";
                var like = cb.or(cb.like(cb.lower(root.get("publicId")), value, '\\'),
                        cb.like(cb.lower(root.get("assignedStaff")), value, '\\'));
                try {
                    Long numeric = Long.valueOf(search.trim());
                    like = cb.or(like, cb.equal(root.get("id"), numeric),
                            cb.equal(root.get("reservation").get("id"), numeric),
                            cb.equal(root.get("request").get("id"), numeric));
                } catch (NumberFormatException ignored) { }
                predicates.add(like);
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
    @Override public Dispatch save(Dispatch value) { return repository.save(value); }
    @Override public Dispatch saveAndFlush(Dispatch value) { return repository.saveAndFlush(value); }
    @Override public long count() { return repository.count(); }
    @Override public Optional<Dispatch> findByIdempotencyKey(String key) { return repository.findByIdempotencyKey(key); }
    @Override public boolean existsByReservationId(Long id) { return repository.existsByReservationId(id); }
    @Override public List<Dispatch> findByRequestId(Long id) { return repository.findByRequestId(id); }
    @Override public long countByStatus(Dispatch.Status status) { return repository.countByStatus(status); }
    @Override public long countByOrganizationIdAndStatus(Long id, Dispatch.Status status) {
        return repository.countByOrganizationIdAndStatus(id, status);
    }
}
