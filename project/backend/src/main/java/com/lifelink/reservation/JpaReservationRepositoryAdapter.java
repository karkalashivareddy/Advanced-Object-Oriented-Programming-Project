package com.lifelink.reservation;

import java.time.Instant;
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
class JpaReservationRepositoryAdapter implements ReservationRepository {
    private final JpaReservationDataRepository repository;
    JpaReservationRepositoryAdapter(JpaReservationDataRepository repository) { this.repository = repository; }
    @Override public Optional<Reservation> findById(Long id) { return repository.findById(id); }
    @Override public List<Reservation> findAll() { return repository.findAll(); }
    @Override public Page<Reservation> findPageByOrganizations(Collection<Long> organizationIds,
            Reservation.Status status, Long organizationId, Long unitId, Long requestId, String search,
            Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return repository.findAll(criteria(organizationIds, status, organizationId, unitId, requestId, search), pageable);
    }
    @Override public Page<Reservation> findPageUnscoped(Reservation.Status status, Long organizationId,
            Long unitId, Long requestId, String search, Pageable pageable) {
        return repository.findAll(criteria(null, status, organizationId, unitId, requestId, search), pageable);
    }
    private Specification<Reservation> criteria(Collection<Long> organizationIds, Reservation.Status status,
            Long organizationId, Long unitId, Long requestId, String search) {
        return (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (organizationIds != null) predicates.add(root.get("organization").get("id").in(organizationIds));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (organizationId != null) predicates.add(cb.equal(root.get("organization").get("id"), organizationId));
            if (unitId != null) predicates.add(cb.equal(root.get("bloodUnit").get("id"), unitId));
            if (requestId != null) predicates.add(cb.equal(root.get("request").get("id"), requestId));
            if (search != null && !search.isBlank()) {
                String value = "%" + search.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\")
                        .replace("%", "\\%").replace("_", "\\_") + "%";
                var like = cb.like(cb.lower(root.get("publicId")), value, '\\');
                try {
                    Long numeric = Long.valueOf(search.trim());
                    like = cb.or(like, cb.equal(root.get("id"), numeric),
                            cb.equal(root.get("bloodUnit").get("id"), numeric),
                            cb.equal(root.get("request").get("id"), numeric));
                } catch (NumberFormatException ignored) { }
                predicates.add(like);
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
    @Override public Reservation save(Reservation value) { return repository.save(value); }
    @Override public Reservation saveAndFlush(Reservation value) { return repository.saveAndFlush(value); }
    @Override public Optional<Reservation> findByIdempotencyKey(String key) { return repository.findByIdempotencyKey(key); }
    @Override public List<Reservation> findExpired(Instant now) { return repository.findExpired(now); }
    @Override public List<Reservation> findByRequestId(Long id) { return repository.findByRequestId(id); }
    @Override public long countByStatus(Reservation.Status status) { return repository.countByStatus(status); }
    @Override public long countByOrganizationIdAndStatus(Long id, Reservation.Status status) {
        return repository.countByOrganizationIdAndStatus(id, status);
    }
    @Override public void markActiveUnit(Long id) { repository.markActiveUnit(id); }
    @Override public void clearActiveUnit(Long id) { repository.clearActiveUnit(id); }
}
