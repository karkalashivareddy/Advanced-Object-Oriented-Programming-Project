package com.lifelink.inventory;

import com.lifelink.organization.Organization;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "storage_locations")
@CompoundIndex(name = "uq_storage_code", def = "{'organizationId': 1, 'code': 1}", unique = true)
class StorageLocationDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long organizationId;
    private String code;
    private String name;
    private boolean active;

    protected StorageLocationDocument() { }
    static StorageLocationDocument fromDomain(StorageLocation location, boolean isNew) {
        StorageLocationDocument document = new StorageLocationDocument();
        document.id = location.getId();
        document.publicId = location.getPublicId();
        document.createdAt = location.getCreatedAt();
        document.updatedAt = location.getUpdatedAt();
        document.version = isNew ? null : location.getVersion();
        document.organizationId = location.getOrganization().getId();
        document.code = location.getCode();
        document.name = location.getName();
        document.active = location.isActive();
        return document;
    }
    StorageLocation toDomain(Organization organization) {
        StorageLocation location = new StorageLocation();
        location.restoreMongoState(organization, code, name, active, id, publicId, createdAt, updatedAt,
                version == null ? 0 : version);
        return location;
    }
    void updateMetadataFrom(StorageLocation location) {
        location.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
    Long getOrganizationId() { return organizationId; }
}
