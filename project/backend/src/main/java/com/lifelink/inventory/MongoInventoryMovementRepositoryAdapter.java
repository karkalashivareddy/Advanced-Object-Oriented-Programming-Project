package com.lifelink.inventory;

import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
class MongoInventoryMovementRepositoryAdapter implements InventoryMovementRepository {
    private final MongoInventoryMovementDataRepository repository;
    private final BloodUnitRepository units;
    private final UserRepository users;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    MongoInventoryMovementRepositoryAdapter(MongoInventoryMovementDataRepository repository, BloodUnitRepository units,
            UserRepository users, com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.units = units;
        this.users = users;
        this.sequences = sequences;
    }
    @Override public InventoryMovement save(InventoryMovement movement) {
        boolean isNew = movement.getId() == null;
        if (isNew) movement.assignMongoGeneratedId(sequences.next(InventoryMovement.class.getName()));
        movement.prepareMongoPersistence(Instant.now());
        InventoryMovementDocument saved = repository.save(InventoryMovementDocument.fromDomain(movement, isNew));
        saved.updateMetadataFrom(movement);
        return movement;
    }
    @Override public long count() { return repository.count(); }
    @Override public List<InventoryMovement> findByUnitIdOrderByOccurredAtDesc(Long unitId) {
        return repository.findByUnitIdOrderByOccurredAtDesc(unitId).stream().map(document -> {
            BloodUnit unit = units.findById(document.getUnitId())
                    .orElseThrow(() -> new IllegalStateException("Inventory movement references a missing unit"));
            User actor = document.getActorId() == null ? null : users.findById(document.getActorId()).orElse(null);
            return document.toDomain(unit, actor);
        }).toList();
    }
}
