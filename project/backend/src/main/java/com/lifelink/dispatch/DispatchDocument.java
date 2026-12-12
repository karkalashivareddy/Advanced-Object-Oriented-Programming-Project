package com.lifelink.dispatch;

import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.organization.Organization;
import com.lifelink.reservation.Reservation;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "dispatches")
@CompoundIndexes({
        @CompoundIndex(name = "ix_dispatch_org_status_departed",
                def = "{'organizationId': 1, 'status': 1, 'dispatchedAt': -1, '_id': -1}"),
        @CompoundIndex(name = "ix_dispatch_org_status_delivered",
                def = "{'organizationId': 1, 'status': 1, 'deliveredAt': 1, '_id': 1}")
})
class DispatchDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    @Indexed(unique = true, name = "uq_dispatch_reservation") private Long reservationId;
    private Long requestId;
    private Long organizationId;
    private String assignedStaff;
    @Indexed(unique = true, sparse = true, name = "uq_dispatch_idempotency_key") private String idempotencyKey;
    private Dispatch.Status status;
    private Instant dispatchedAt;
    private Instant deliveredAt;
    private String recipientName;
    private String incidentDescription;

    protected DispatchDocument() { }
    static DispatchDocument fromDomain(Dispatch dispatch, boolean isNew) {
        DispatchDocument document = new DispatchDocument();
        document.id = dispatch.getId();
        document.publicId = dispatch.getPublicId();
        document.createdAt = dispatch.getCreatedAt();
        document.updatedAt = dispatch.getUpdatedAt();
        document.version = isNew ? null : dispatch.getVersion();
        document.reservationId = dispatch.getReservation().getId();
        document.requestId = dispatch.getRequest().getId();
        document.organizationId = dispatch.getOrganization().getId();
        document.assignedStaff = dispatch.getAssignedStaff();
        document.idempotencyKey = dispatch.getIdempotencyKey();
        document.status = dispatch.getStatus();
        document.dispatchedAt = dispatch.getDispatchedAt();
        document.deliveredAt = dispatch.getDeliveredAt();
        document.recipientName = dispatch.getRecipientName();
        document.incidentDescription = dispatch.getIncidentDescription();
        return document;
    }
    Dispatch toDomain(Reservation reservation, EmergencyRequest request, Organization organization) {
        Dispatch dispatch = new Dispatch();
        dispatch.restoreMongoState(reservation, request, organization, assignedStaff, idempotencyKey, status,
                dispatchedAt, deliveredAt, recipientName, incidentDescription, id, publicId, createdAt, updatedAt,
                version == null ? 0 : version);
        return dispatch;
    }
    void updateMetadataFrom(Dispatch dispatch) {
        dispatch.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
    Long getReservationId() { return reservationId; }
    Long getRequestId() { return requestId; }
    Long getOrganizationId() { return organizationId; }
}
