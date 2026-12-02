package com.lifelink.donor;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("appointments")
@CompoundIndex(name = "ix_appointments_donor_schedule", def = "{'donorId': 1, 'scheduledAt': -1}")
@CompoundIndex(name = "ix_appointments_org_schedule", def = "{'organizationId': 1, 'scheduledAt': -1}")
public class AppointmentDocument {
    @Id private Long id;
    private Long donorId;
    private Long organizationId;
    private Instant scheduledAt;
    private Appointment.Status status;
    private String notes;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;

    protected AppointmentDocument() {
    }

    static AppointmentDocument fromDomain(Appointment appointment, boolean isNew) {
        AppointmentDocument document = new AppointmentDocument();
        document.id = appointment.getId();
        document.donorId = appointment.getDonor().getId();
        document.organizationId = appointment.getOrganization().getId();
        document.scheduledAt = appointment.getScheduledAt();
        document.status = appointment.getStatus();
        document.notes = appointment.getNotes();
        document.publicId = appointment.getPublicId();
        document.createdAt = appointment.getCreatedAt();
        document.updatedAt = appointment.getUpdatedAt();
        document.version = isNew ? null : appointment.getVersion();
        return document;
    }

    Appointment toDomain(DonorProfile donor, com.lifelink.organization.Organization organization) {
        Appointment appointment = Appointment.restoreMongo(donor, organization, scheduledAt, status, notes);
        appointment.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return appointment;
    }

    void updateMetadataFrom(Appointment appointment) {
        appointment.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long getDonorId() { return donorId; }
    Long getOrganizationId() { return organizationId; }
}
