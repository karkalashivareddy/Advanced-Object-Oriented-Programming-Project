package com.lifelink.emergency;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaEmergencyRequestRepositoryAdapter implements EmergencyRequestRepository {
    private final JpaEmergencyRequestDataRepository repository;
    JpaEmergencyRequestRepositoryAdapter(JpaEmergencyRequestDataRepository repository) { this.repository = repository; }
    @Override public Optional<EmergencyRequest> findById(Long id) { return repository.findById(id); }
    @Override public Optional<EmergencyRequest> findByIdForUpdate(Long id) { return repository.findByIdForUpdate(id); }
    @Override public List<EmergencyRequest> findAll() { return repository.findAll(); }
    @Override public EmergencyRequest save(EmergencyRequest request) { return repository.save(request); }
    @Override public EmergencyRequest saveAndFlush(EmergencyRequest request) { return repository.saveAndFlush(request); }
    @Override public long countByStatus(EmergencyRequest.Status status) { return repository.countByStatus(status); }
    @Override public long countByRequestingOrganizationIdAndStatus(Long id, EmergencyRequest.Status status) {
        return repository.countByRequestingOrganizationIdAndStatus(id, status);
    }
    @Override public List<Long> findExpirableIds(Instant now, Collection<EmergencyRequest.Status> statuses) {
        return repository.findExpirableIds(now, statuses);
    }
}
