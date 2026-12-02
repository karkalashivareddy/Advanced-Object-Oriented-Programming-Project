package com.lifelink.inventory;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoInventoryMovementDataRepository extends MongoRepository<InventoryMovementDocument, Long> {
    List<InventoryMovementDocument> findByUnitIdOrderByOccurredAtDesc(Long unitId);
}
