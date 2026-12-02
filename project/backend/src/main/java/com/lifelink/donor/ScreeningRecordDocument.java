package com.lifelink.donor;

import com.lifelink.identity.User;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("screening_records")
@CompoundIndex(name = "ix_screenings_donation_created", def = "{'donationId': 1, 'createdAt': -1}")
public class ScreeningRecordDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long donationId;
    private boolean passed;
    private String notes;
    private Long screenedById;
    private Instant screenedAt;

    protected ScreeningRecordDocument() {
    }

    static ScreeningRecordDocument fromDomain(ScreeningRecord screening, boolean isNew) {
        ScreeningRecordDocument document = new ScreeningRecordDocument();
        document.id = screening.getId();
        document.publicId = screening.getPublicId();
        document.createdAt = screening.getCreatedAt();
        document.updatedAt = screening.getUpdatedAt();
        document.version = isNew ? null : screening.getVersion();
        document.donationId = screening.getDonation().getId();
        document.passed = screening.isPassed();
        document.notes = screening.getNotes();
        document.screenedById = screening.getScreenedBy().getId();
        document.screenedAt = screening.getScreenedAt();
        return document;
    }

    ScreeningRecord toDomain(Donation donation, User user) {
        ScreeningRecord screening = new ScreeningRecord(donation, passed, notes, user);
        screening.restoreMongoScreenedAt(screenedAt);
        screening.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return screening;
    }

    void updateMetadataFrom(ScreeningRecord screening) {
        screening.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long donationIdForMapping() { return donationId; }
    Long screenedByIdForMapping() { return screenedById; }
}
