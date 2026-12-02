package com.lifelink.donor;

import com.lifelink.common.GeoPoint;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

@Document("donor_profiles")
@CompoundIndex(name = "ix_donor_profiles_blood_availability", def = "{'bloodGroup': 1, 'availability': 1}")
public class DonorProfileDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    @Indexed(unique = true, name = "uq_donor_profiles_user")
    private Long userId;
    private com.lifelink.common.BloodGroup bloodGroup;
    private LocalDate dateOfBirth;
    private String address;
    private String city;
    private String state;
    private String preferredContact;
    private DonorProfile.Availability availability;
    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE, name = "ix_donor_profiles_location")
    private GeoJsonPoint location;
    private Instant locationUpdatedAt;

    protected DonorProfileDocument() {
    }

    static DonorProfileDocument fromDomain(DonorProfile profile, boolean isNew) {
        DonorProfileDocument document = new DonorProfileDocument();
        document.id = profile.getId();
        document.publicId = profile.getPublicId();
        document.createdAt = profile.getCreatedAt();
        document.updatedAt = profile.getUpdatedAt();
        document.version = isNew ? null : profile.getVersion();
        document.userId = profile.getUser().getId();
        document.bloodGroup = profile.getBloodGroup();
        document.dateOfBirth = profile.getDateOfBirth();
        document.address = profile.getAddress();
        document.city = profile.getCity();
        document.state = profile.getState();
        document.preferredContact = profile.getPreferredContact();
        document.availability = profile.getAvailability();
        GeoPoint point = profile.location();
        document.location = point == null ? null : new GeoJsonPoint(point.longitude(), point.latitude());
        document.locationUpdatedAt = point == null ? null : profile.getLocationUpdatedAt();
        return document;
    }

    DonorProfile toDomain(com.lifelink.identity.User user) {
        DonorProfile profile = new DonorProfile(user, bloodGroup, dateOfBirth, address, city, state, preferredContact);
        profile.setAvailability(availability);
        if (location != null && locationUpdatedAt != null) {
            profile.updateLocation(new GeoPoint(location.getY(), location.getX()), locationUpdatedAt);
        }
        profile.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return profile;
    }

    Long userIdForMapping() {
        return userId;
    }

    void updateMetadataFrom(DonorProfile profile) {
        profile.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long getUserIdForMapping() { return userId; }
}
