package com.lifelink.donor;

import com.lifelink.organization.Organization;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("donations")
@CompoundIndex(name = "ix_donations_org_donated", def = "{'organizationId': 1, 'donatedAt': -1}")
@CompoundIndex(name = "ix_donations_donor_donated", def = "{'donorId': 1, 'donatedAt': -1}")
@CompoundIndex(name = "ix_donations_donor_org", def = "{'donorId': 1, 'organizationId': 1}")
public class DonationDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long donorId;
    private Long organizationId;
    private Long appointmentId;
    private Instant donatedAt;
    private Donation.Status status;
    private String notes;

    protected DonationDocument() {
    }

    static DonationDocument fromDomain(Donation donation, boolean isNew) {
        DonationDocument document = new DonationDocument();
        document.id = donation.getId();
        document.publicId = donation.getPublicId();
        document.createdAt = donation.getCreatedAt();
        document.updatedAt = donation.getUpdatedAt();
        document.version = isNew ? null : donation.getVersion();
        document.donorId = donation.getDonor().getId();
        document.organizationId = donation.getOrganization().getId();
        document.appointmentId = donation.getAppointment() == null ? null : donation.getAppointment().getId();
        document.donatedAt = donation.getDonatedAt();
        document.status = donation.getStatus();
        document.notes = donation.getNotes();
        return document;
    }

    Donation toDomain(DonorProfile donor, Organization organization) {
        Appointment appointment = appointmentId == null ? null : Appointment.mongoReference(appointmentId);
        Donation donation = new Donation(donor, organization, appointment, donatedAt, notes);
        donation.restoreMongoStatus(status);
        donation.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return donation;
    }

    void updateMetadataFrom(Donation donation) {
        donation.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long donorIdForMapping() { return donorId; }
    Long organizationIdForMapping() { return organizationId; }
}
