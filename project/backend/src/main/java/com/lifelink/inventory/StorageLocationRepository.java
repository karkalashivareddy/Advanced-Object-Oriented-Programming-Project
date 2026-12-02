package com.lifelink.inventory;

import java.util.List;
import java.util.Optional;

public interface StorageLocationRepository {
    Optional<StorageLocation> findById(Long id);
    StorageLocation save(StorageLocation location);
    List<StorageLocation> findByOrganizationId(Long organizationId);
}
