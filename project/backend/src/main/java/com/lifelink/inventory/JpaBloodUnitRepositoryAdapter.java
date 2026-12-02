package com.lifelink.inventory;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaBloodUnitRepositoryAdapter implements BloodUnitRepository {
    private final JpaBloodUnitDataRepository repository;
    JpaBloodUnitRepositoryAdapter(JpaBloodUnitDataRepository repository) { this.repository = repository; }
    @Override public Optional<BloodUnit> findById(Long id) { return repository.findById(id); }
    @Override public Optional<BloodUnit> findByIdForUpdate(Long id) { return repository.findByIdForUpdate(id); }
    @Override public BloodUnit save(BloodUnit unit) { return repository.save(unit); }
    @Override public BloodUnit saveAndFlush(BloodUnit unit) { return repository.saveAndFlush(unit); }
    @Override public List<BloodUnit> findAll() { return repository.findAll(); }
    @Override public long count() { return repository.count(); }
    @Override public List<BloodUnit> findAvailableCandidatesForOrganizations(Collection<Long> ids, BloodGroup group,
            ComponentType component, Instant now) {
        return repository.findAvailableCandidatesForOrganizations(ids, group, component, now);
    }
    @Override public List<BloodUnit> findAvailableCandidates(Long orgId, BloodGroup group, ComponentType component,
            Instant now) { return repository.findAvailableCandidates(orgId, group, component, now); }
    @Override public Page<BloodUnit> search(Long orgId, BloodGroup group, ComponentType component,
            BloodUnit.Status status, Integer days, Instant cutoff, Pageable pageable) {
        return repository.search(orgId, group, component, status, days, cutoff, pageable);
    }
    @Override public long countByOrganizationIdAndStatus(Long id, BloodUnit.Status status) {
        return repository.countByOrganizationIdAndStatus(id, status);
    }
    @Override public long countByStatus(BloodUnit.Status status) { return repository.countByStatus(status); }
    @Override public List<BloodUnit> findByDonationId(Long id) { return repository.findByDonation_Id(id); }
    @Override public List<BloodUnit> findExpiring(Instant cutoff, List<BloodUnit.Status> statuses) {
        return repository.findExpiring(cutoff, statuses);
    }
    @Override public List<BloodUnit> findExpiringBetween(Instant from, Instant cutoff, List<BloodUnit.Status> statuses) {
        return repository.findExpiringBetween(from, cutoff, statuses);
    }
    @Override public boolean reserveIfAvailable(BloodUnit unit, Long reservationId, Instant now) {
        boolean available = repository.findByIdForUpdate(unit.getId())
                .filter(persisted -> persisted.getStatus() == BloodUnit.Status.AVAILABLE && persisted.isReleased()
                        && persisted.getExpiresAt().isAfter(now) && persisted.getActiveReservationId() == null)
                .isPresent();
        if (available) {
            unit.reserve(reservationId, now);
            repository.save(unit);
        }
        return available;
    }
}
