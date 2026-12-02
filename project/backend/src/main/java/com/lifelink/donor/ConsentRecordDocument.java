package com.lifelink.donor;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("consents")
@CompoundIndex(name = "ix_consents_donor_type_active", def = "{'donorId': 1, 'type': 1, 'granted': 1, 'withdrawnAt': 1}")
@CompoundIndex(name = "ix_consents_discovery_eligible",
        def = "{'type': 1, 'granted': 1, 'withdrawnAt': 1, 'donorId': 1}")
public class ConsentRecordDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long donorId;
    private String type;
    private boolean granted;
    private Instant grantedAt;
    private Instant withdrawnAt;

    protected ConsentRecordDocument() {
    }

    static ConsentRecordDocument fromDomain(ConsentRecord consent, boolean isNew) {
        ConsentRecordDocument document = new ConsentRecordDocument();
        document.id = consent.getId();
        document.publicId = consent.getPublicId();
        document.createdAt = consent.getCreatedAt();
        document.updatedAt = consent.getUpdatedAt();
        document.version = isNew ? null : consent.getVersion();
        document.donorId = consent.getDonor().getId();
        document.type = consent.getType();
        document.granted = consent.isGranted();
        document.grantedAt = consent.getGrantedAt();
        document.withdrawnAt = consent.getWithdrawnAt();
        return document;
    }

    ConsentRecord toDomain(DonorProfile donor) {
        ConsentRecord consent = new ConsentRecord(donor, type, granted);
        consent.restoreMongoState(granted, grantedAt, withdrawnAt);
        consent.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return consent;
    }

    void updateMetadataFrom(ConsentRecord consent) {
        consent.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long donorIdForMapping() { return donorId; }
}
