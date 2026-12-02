package com.lifelink.organization;

import com.lifelink.common.GeoPoint;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "organizations")
public class OrganizationDocument {
    @Id
    private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;
    private String name;
    private Organization.Type type;
    @Indexed(unique = true, name = "uq_organizations_registration_code")
    private String registrationCode;
    private String city;
    private String state;
    private String contactEmail;
    private String phone;
    private boolean verified;
    private boolean active;
    private String serviceArea;
    private Double latitude;
    private Double longitude;
    private Instant locationUpdatedAt;

    protected OrganizationDocument() {
    }

    static OrganizationDocument fromDomain(Organization organization, boolean isNew) {
        OrganizationDocument document = new OrganizationDocument();
        document.id = organization.getId();
        document.publicId = organization.getPublicId();
        document.createdAt = organization.getCreatedAt();
        document.updatedAt = organization.getUpdatedAt();
        document.version = isNew ? null : organization.getVersion();
        document.name = organization.getName();
        document.type = organization.getType();
        document.registrationCode = organization.getRegistrationCode();
        document.city = organization.getCity();
        document.state = organization.getState();
        document.contactEmail = organization.getContactEmail();
        document.phone = organization.getPhone();
        document.verified = organization.isVerified();
        document.active = organization.isActive();
        document.serviceArea = organization.getServiceArea();
        GeoPoint location = organization.location();
        if (location != null) {
            document.latitude = location.latitude();
            document.longitude = location.longitude();
        }
        document.locationUpdatedAt = organization.getLocationUpdatedAt();
        return document;
    }

    Organization toDomain() {
        Organization organization = new Organization(name, type, registrationCode, city, state,
                contactEmail, phone, serviceArea);
        if (verified) organization.verify();
        if (!active) organization.deactivate();
        if (latitude != null && longitude != null && locationUpdatedAt != null) {
            organization.updateLocation(new GeoPoint(latitude, longitude), locationUpdatedAt);
        }
        organization.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return organization;
    }

    void updateMetadataFrom(Organization organization) {
        organization.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
}
