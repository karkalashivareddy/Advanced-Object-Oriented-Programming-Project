package com.lifelink.common;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@MappedSuperclass
public abstract class BaseEntity {
    @Id
    @org.springframework.data.annotation.Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false, length = 36)
    private String publicId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected BaseEntity() {
        this.publicId = UUID.randomUUID().toString();
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (publicId == null || publicId.isBlank()) {
            publicId = UUID.randomUUID().toString();
        }
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public final void assignMongoGeneratedId(long generatedId) {
        if (id != null || generatedId < 1) {
            throw new IllegalStateException("MongoDB may assign an identifier only once");
        }
        id = generatedId;
    }

    public final void prepareMongoPersistence(Instant now) {
        if (id == null) {
            throw new IllegalStateException("MongoDB identifier must be assigned before conversion");
        }
        if (publicId == null || publicId.isBlank()) {
            publicId = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    public final void restoreMongoMetadata(Long restoredId, String restoredPublicId,
                                           Instant restoredCreatedAt, Instant restoredUpdatedAt,
                                           long restoredVersion) {
        if (restoredId == null || restoredId < 1 || restoredPublicId == null
                || restoredCreatedAt == null || restoredUpdatedAt == null || restoredVersion < 0) {
            throw new IllegalArgumentException("Invalid persisted MongoDB metadata");
        }
        id = restoredId;
        publicId = restoredPublicId;
        createdAt = restoredCreatedAt;
        updatedAt = restoredUpdatedAt;
        version = restoredVersion;
    }

    public Long getId() {
        return id;
    }

    public String getPublicId() {
        return publicId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
