package com.lifelink.identity;

import java.time.Instant;
import java.util.Set;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "users")
public class UserDocument {
    @Id
    private Long id;
    @Indexed(unique = true, name = "uq_users_email")
    private String email;
    private String passwordHash;
    private String fullName;
    private String phone;
    private User.Status status;
    private long tokenVersion;
    private Set<Role> roles;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected UserDocument() {
    }

    static UserDocument fromDomain(User user, boolean isNew) {
        UserDocument document = new UserDocument();
        document.id = user.getId();
        document.email = user.getEmail();
        document.passwordHash = user.getPasswordHash();
        document.fullName = user.getFullName();
        document.phone = user.getPhone();
        document.status = user.getStatus();
        document.tokenVersion = user.getTokenVersion();
        document.roles = user.getRoles();
        document.publicId = user.getPublicId();
        document.createdAt = user.getCreatedAt();
        document.updatedAt = user.getUpdatedAt();
        document.version = isNew ? null : user.getVersion();
        return document;
    }

    User toDomain() {
        User user = new User(email, passwordHash, fullName, phone, status, roles);
        user.restoreTokenVersion(tokenVersion);
        user.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        return user;
    }

    void updateMetadataFrom(User user) {
        user.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
        user.restoreTokenVersion(tokenVersion);
    }
}
