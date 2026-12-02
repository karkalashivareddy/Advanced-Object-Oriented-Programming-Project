package com.lifelink.emergency;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import com.lifelink.organization.Organization;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "emergency_requests")
class EmergencyRequestDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    @Indexed(unique = true, name = "uq_emergency_request_number") private String requestNumber;
    private Long requestingOrganizationId;
    private String patientRef;
    private BloodGroup bloodGroup;
    private ComponentType componentType;
    private int quantity;
    private EmergencyRequest.Priority priority;
    private Instant requiredBy;
    private EmergencyRequest.Status status;
    private String reason;
    private Long createdBy;
    private Long verifiedBy;
    private Long approvedBy;

    protected EmergencyRequestDocument() { }
    static EmergencyRequestDocument fromDomain(EmergencyRequest request, boolean isNew) {
        EmergencyRequestDocument document = new EmergencyRequestDocument();
        document.id = request.getId();
        document.publicId = request.getPublicId();
        document.createdAt = request.getCreatedAt();
        document.updatedAt = request.getUpdatedAt();
        document.version = isNew ? null : request.getVersion();
        document.requestNumber = request.getRequestNumber();
        document.requestingOrganizationId = request.getRequestingOrganization().getId();
        document.patientRef = request.getPatientRef();
        document.bloodGroup = request.getBloodGroup();
        document.componentType = request.getComponentType();
        document.quantity = request.getQuantity();
        document.priority = request.getPriority();
        document.requiredBy = request.getRequiredBy();
        document.status = request.getStatus();
        document.reason = request.getReason();
        document.createdBy = request.getCreatedBy();
        document.verifiedBy = request.getVerifiedBy();
        document.approvedBy = request.getApprovedBy();
        return document;
    }
    EmergencyRequest toDomain(Organization organization) {
        EmergencyRequest request = new EmergencyRequest();
        request.restoreMongoState(requestNumber, organization, patientRef, bloodGroup, componentType, quantity, priority,
                requiredBy, status, reason, createdBy, verifiedBy, approvedBy, id, publicId, createdAt, updatedAt,
                version == null ? 0 : version);
        return request;
    }
    void updateMetadataFrom(EmergencyRequest request) {
        request.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
    Long getOrganizationId() { return requestingOrganizationId; }
    Long getId() { return id; }
    Instant getRequiredBy() { return requiredBy; }
    EmergencyRequest.Status getStatus() { return status; }
}
