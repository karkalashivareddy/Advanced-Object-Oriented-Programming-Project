package com.lifelink.reservation;

import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.inventory.BloodUnit;
import com.lifelink.organization.Organization;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "reservations")
class ReservationDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long bloodUnitId;
    private Long requestId;
    private Long organizationId;
    private Reservation.Status status;
    private Instant expiresAt;
    private Instant confirmedAt;
    @Indexed(unique = true, name = "uq_reservations_idempotency_key") private String idempotencyKey;
    @Indexed(unique = true, sparse = true, name = "uq_reservations_active_unit") private Long activeUnitId;

    protected ReservationDocument() { }
    static ReservationDocument fromDomain(Reservation reservation, boolean isNew) {
        ReservationDocument document = new ReservationDocument();
        document.id = reservation.getId();
        document.publicId = reservation.getPublicId();
        document.createdAt = reservation.getCreatedAt();
        document.updatedAt = reservation.getUpdatedAt();
        document.version = isNew ? null : reservation.getVersion();
        document.bloodUnitId = reservation.getBloodUnit().getId();
        document.requestId = reservation.getRequest().getId();
        document.organizationId = reservation.getOrganization().getId();
        document.status = reservation.getStatus();
        document.expiresAt = reservation.getExpiresAt();
        document.confirmedAt = reservation.getConfirmedAt();
        document.idempotencyKey = reservation.getIdempotencyKey();
        return document;
    }
    Reservation toDomain(BloodUnit unit, EmergencyRequest request, Organization organization) {
        Reservation reservation = new Reservation();
        reservation.restoreMongoState(unit, request, organization, status, expiresAt, confirmedAt, idempotencyKey,
                id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return reservation;
    }
    void updateMetadataFrom(Reservation reservation) {
        reservation.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
    Long getBloodUnitId() { return bloodUnitId; }
    Long getRequestId() { return requestId; }
    Long getOrganizationId() { return organizationId; }
}
