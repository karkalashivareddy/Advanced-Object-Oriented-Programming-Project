package com.lifelink.identity;

import com.lifelink.organization.Organization;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "organization_memberships")
@CompoundIndexes({
        @CompoundIndex(name = "uq_membership_user_org", def = "{'userId': 1, 'organizationId': 1}", unique = true),
        @CompoundIndex(name = "ix_membership_org_user", def = "{'organizationId': 1, 'userId': 1}")
})
public class OrganizationMembershipDocument {
    @Id
    private Long id;
    private Long userId;
    private Long organizationId;
    private Role role;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected OrganizationMembershipDocument() {
    }

    static OrganizationMembershipDocument fromDomain(OrganizationMembership membership, boolean isNew) {
        OrganizationMembershipDocument document = new OrganizationMembershipDocument();
        document.id = membership.getId();
        document.userId = membership.getUser().getId();
        document.organizationId = membership.getOrganization().getId();
        document.role = membership.getRole();
        document.publicId = membership.getPublicId();
        document.createdAt = membership.getCreatedAt();
        document.updatedAt = membership.getUpdatedAt();
        document.version = isNew ? null : membership.getVersion();
        return document;
    }

    OrganizationMembership toDomain(User user, Organization organization) {
        OrganizationMembership membership = new OrganizationMembership(user, organization, role);
        membership.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return membership;
    }

    void updateMetadataFrom(OrganizationMembership membership) {
        membership.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }

    Long getUserId() { return userId; }
    Long getOrganizationId() { return organizationId; }
}
