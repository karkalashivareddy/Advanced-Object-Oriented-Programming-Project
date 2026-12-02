package com.lifelink.inventory;

import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaStorageLocationRepositoryAdapter implements StorageLocationRepository {
    private final JpaStorageLocationDataRepository repository;
    JpaStorageLocationRepositoryAdapter(JpaStorageLocationDataRepository repository) { this.repository = repository; }
    @Override public Optional<StorageLocation> findById(Long id) { return repository.findById(id); }
    @Override public StorageLocation save(StorageLocation location) { return repository.save(location); }
    @Override public List<StorageLocation> findByOrganizationId(Long id) { return repository.findByOrganizationId(id); }
}
