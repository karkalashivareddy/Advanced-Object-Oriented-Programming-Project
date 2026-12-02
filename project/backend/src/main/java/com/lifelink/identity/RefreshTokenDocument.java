package com.lifelink.identity;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "refresh_tokens")
public class RefreshTokenDocument {
    @Id
    private Long id;
    private Long userId;
    @Indexed(unique = true, name = "uq_refresh_tokens_token_hash")
    private String tokenHash;
    private Instant expiresAt;
    private Instant revokedAt;
    private Instant createdAt;

    protected RefreshTokenDocument() {
    }

    static RefreshTokenDocument fromDomain(RefreshToken token) {
        RefreshTokenDocument document = new RefreshTokenDocument();
        document.id = token.getId();
        document.userId = token.getUser().getId();
        document.tokenHash = token.getTokenHash();
        document.expiresAt = token.getExpiresAt();
        document.revokedAt = token.getRevokedAt();
        document.createdAt = token.getCreatedAt();
        return document;
    }

    RefreshToken toDomain(User user) {
        RefreshToken token = new RefreshToken(user, tokenHash, expiresAt);
        token.assignMongoGeneratedId(id);
        token.restoreMongoCreatedAt(createdAt);
        if (revokedAt != null) {
            token.revoke(revokedAt);
        }
        return token;
    }

    Long getUserId() { return userId; }
    String getTokenHash() { return tokenHash; }
}
