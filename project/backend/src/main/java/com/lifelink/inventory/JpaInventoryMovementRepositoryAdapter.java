package com.lifelink.inventory;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaInventoryMovementRepositoryAdapter implements InventoryMovementRepository {
    private final JpaInventoryMovementDataRepository repository;
    JpaInventoryMovementRepositoryAdapter(JpaInventoryMovementDataRepository repository) { this.repository = repository; }
    @Override public InventoryMovement save(InventoryMovement movement) { return repository.save(movement); }
    @Override public long count() { return repository.count(); }
    @Override public List<InventoryMovement> findByUnitIdOrderByOccurredAtDesc(Long id) {
        return repository.findByUnitIdOrderByOccurredAtDesc(id);
    }
}
