package com.lifelink.inventory;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "inventory_movements")
class InventoryMovementDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long unitId;
    private String fromStatus;
    private String toStatus;
    private String reason;
    private Long actorId;
    private Instant occurredAt;
    protected InventoryMovementDocument() { }
    static InventoryMovementDocument fromDomain(InventoryMovement movement, boolean isNew) {
        InventoryMovementDocument document = new InventoryMovementDocument();
        document.id = movement.getId();
        document.publicId = movement.getPublicId();
        document.createdAt = movement.getCreatedAt();
        document.updatedAt = movement.getUpdatedAt();
        document.version = isNew ? null : movement.getVersion();
        document.unitId = movement.getUnit().getId();
        document.fromStatus = movement.getFromStatus();
        document.toStatus = movement.getToStatus();
        document.reason = movement.getReason();
        document.actorId = movement.getActor() == null ? null : movement.getActor().getId();
        document.occurredAt = movement.getOccurredAt();
        return document;
    }
    InventoryMovement toDomain(BloodUnit unit, com.lifelink.identity.User actor) {
        InventoryMovement movement = new InventoryMovement();
        movement.restoreMongoState(unit, fromStatus, toStatus, reason, actor, occurredAt, id, publicId,
                createdAt, updatedAt, version == null ? 0 : version);
        return movement;
    }
    void updateMetadataFrom(InventoryMovement movement) {
        movement.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
    Long getUnitId() { return unitId; }
    Long getActorId() { return actorId; }
}
