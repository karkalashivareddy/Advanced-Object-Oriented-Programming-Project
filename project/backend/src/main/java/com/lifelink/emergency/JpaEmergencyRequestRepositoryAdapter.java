package com.lifelink.emergency;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaEmergencyRequestRepositoryAdapter implements EmergencyRequestRepository {
    private final JpaEmergencyRequestDataRepository repository;
    JpaEmergencyRequestRepositoryAdapter(JpaEmergencyRequestDataRepository repository) { this.repository = repository; }
    @Override public Optional<EmergencyRequest> findById(Long id) { return repository.findById(id); }
    @Override public Optional<EmergencyRequest> findByIdForUpdate(Long id) { return repository.findByIdForUpdate(id); }
    @Override public List<EmergencyRequest> findAll() { return repository.findAll(); }
    @Override public Page<EmergencyRequest> findPageByOrganizations(Collection<Long> organizationIds,
            EmergencyRequest.Status status, EmergencyRequest.Priority priority, String search, Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return repository.findAll(filter(organizationIds, status, priority, search), pageable);
    }
    @Override public Page<EmergencyRequest> findPageUnscoped(EmergencyRequest.Status status,
            EmergencyRequest.Priority priority, String search, Pageable pageable) {
        return repository.findAll(filter(null, status, priority, search), pageable);
    }
    @Override public EmergencyRequest save(EmergencyRequest request) { return repository.save(request); }
    @Override public EmergencyRequest saveAndFlush(EmergencyRequest request) { return repository.saveAndFlush(request); }
    @Override public long countByStatus(EmergencyRequest.Status status) { return repository.countByStatus(status); }
    @Override public long countByRequestingOrganizationIdAndStatus(Long id, EmergencyRequest.Status status) {
        return repository.countByRequestingOrganizationIdAndStatus(id, status);
    }
    @Override public List<Long> findExpirableIds(Instant now, Collection<EmergencyRequest.Status> statuses) {
        return repository.findExpirableIds(now, statuses);
    }

    private Specification<EmergencyRequest> filter(Collection<Long> organizationIds,
            EmergencyRequest.Status status, EmergencyRequest.Priority priority, String search) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (organizationIds != null) {
                predicates.add(root.get("requestingOrganization").get("id").in(organizationIds));
            }
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (priority != null) predicates.add(builder.equal(root.get("priority"), priority));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search) + "%";
                char escape = '\\';
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("requestNumber")), pattern, escape),
                        builder.like(builder.lower(root.get("publicId")), pattern, escape),
                        builder.like(builder.lower(root.get("patientRef")), pattern, escape),
                        builder.like(builder.lower(root.get("reason")), pattern, escape)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
