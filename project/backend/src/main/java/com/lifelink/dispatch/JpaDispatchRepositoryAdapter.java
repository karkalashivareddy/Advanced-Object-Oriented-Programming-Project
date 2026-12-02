package com.lifelink.dispatch;

import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaDispatchRepositoryAdapter implements DispatchRepository {
    private final JpaDispatchDataRepository repository;
    JpaDispatchRepositoryAdapter(JpaDispatchDataRepository repository) { this.repository = repository; }
    @Override public Optional<Dispatch> findById(Long id) { return repository.findById(id); }
    @Override public List<Dispatch> findAll() { return repository.findAll(); }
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
