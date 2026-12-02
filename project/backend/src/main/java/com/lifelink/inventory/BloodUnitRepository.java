package com.lifelink.inventory;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BloodUnitRepository {
    Optional<BloodUnit> findById(Long id);
    Optional<BloodUnit> findByIdForUpdate(Long id);
    BloodUnit save(BloodUnit unit);
    default BloodUnit saveAndFlush(BloodUnit unit) { return save(unit); }
    List<BloodUnit> findAll();
    long count();
    List<BloodUnit> findAvailableCandidatesForOrganizations(Collection<Long> organizationIds,
            BloodGroup bloodGroup, ComponentType componentType, Instant now);
    List<BloodUnit> findAvailableCandidates(Long organizationId, BloodGroup bloodGroup,
            ComponentType componentType, Instant now);
    Page<BloodUnit> search(Long organizationId, BloodGroup bloodGroup, ComponentType componentType,
            BloodUnit.Status status, Integer expiringWithinDays, Instant cutoff, Pageable pageable);
    long countByOrganizationIdAndStatus(Long organizationId, BloodUnit.Status status);
    long countByStatus(BloodUnit.Status status);
    List<BloodUnit> findByDonationId(Long donationId);
    List<BloodUnit> findExpiring(Instant cutoff, List<BloodUnit.Status> statuses);
    List<BloodUnit> findExpiringBetween(Instant from, Instant cutoff, List<BloodUnit.Status> statuses);
    boolean reserveIfAvailable(BloodUnit unit, Long reservationId, Instant now);
}
