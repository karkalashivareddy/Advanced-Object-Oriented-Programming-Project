package com.lifelink.inventory;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoStorageLocationDataRepository extends MongoRepository<StorageLocationDocument, Long> {
    List<StorageLocationDocument> findByOrganizationId(Long organizationId);
}
