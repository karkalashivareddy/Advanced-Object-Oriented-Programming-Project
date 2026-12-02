package com.lifelink.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaInventoryMovementDataRepository extends JpaRepository<InventoryMovement, Long> {
    List<InventoryMovement> findByUnitIdOrderByOccurredAtDesc(Long unitId);
}
