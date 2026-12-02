package com.lifelink.inventory;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import com.lifelink.organization.Organization;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "blood_units")
@CompoundIndex(name = "ix_units_availability", def = "{'status': 1, 'released': 1, 'expiresAt': 1, 'organizationId': 1}")
class BloodUnitDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    @Indexed(unique = true, name = "uq_blood_units_unit_number") private String unitNumber;
    private BloodGroup bloodGroup;
    private ComponentType componentType;
    private BloodUnit.Status status;
    private boolean released;
    private Instant collectedAt;
    private Instant expiresAt;
    private String storageLocation;
    private Long organizationId;
    private Long donationId;
    @Indexed(unique = true, sparse = true, name = "uq_blood_units_active_reservation")
    private Long activeReservationId;

    protected BloodUnitDocument() { }

    static BloodUnitDocument fromDomain(BloodUnit unit, Long donationId, boolean isNew) {
        BloodUnitDocument document = new BloodUnitDocument();
        document.id = unit.getId();
        document.publicId = unit.getPublicId();
        document.createdAt = unit.getCreatedAt();
        document.updatedAt = unit.getUpdatedAt();
        document.version = isNew ? null : unit.getVersion();
        document.unitNumber = unit.getUnitNumber();
        document.bloodGroup = unit.getBloodGroup();
        document.componentType = unit.getComponentType();
        document.status = unit.getStatus();
        document.released = unit.isReleased();
        document.collectedAt = unit.getCollectedAt();
        document.expiresAt = unit.getExpiresAt();
        document.storageLocation = unit.getStorageLocation();
        document.organizationId = unit.getOrganization().getId();
        document.donationId = donationId;
        document.activeReservationId = unit.getActiveReservationId();
        return document;
    }

    BloodUnit toDomain(Organization organization) {
        BloodUnit unit = new BloodUnit();
        unit.restoreMongoState(unitNumber, bloodGroup, componentType, status, released, collectedAt,
                expiresAt, storageLocation, organization, donationId, activeReservationId, id, publicId,
                createdAt, updatedAt, version == null ? 0 : version);
        return unit;
    }

    void updateMetadataFrom(BloodUnit unit) {
        unit.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long getDonationId() { return donationId; }
    Long getOrganizationId() { return organizationId; }
}
