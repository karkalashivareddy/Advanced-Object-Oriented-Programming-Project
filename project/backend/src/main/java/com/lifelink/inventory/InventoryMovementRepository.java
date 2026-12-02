package com.lifelink.inventory;

import java.util.List;

public interface InventoryMovementRepository {
    InventoryMovement save(InventoryMovement movement);
    long count();
    List<InventoryMovement> findByUnitIdOrderByOccurredAtDesc(Long unitId);
}
