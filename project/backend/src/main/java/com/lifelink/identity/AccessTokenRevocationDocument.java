package com.lifelink.identity;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("access_token_revocations")
public class AccessTokenRevocationDocument {
    @Id private String tokenId;
    @Indexed(name = "ttl_access_token_revocations", expireAfter = "0s")
    private Instant expiresAt;

    protected AccessTokenRevocationDocument() {
    }

    AccessTokenRevocationDocument(String tokenId, Instant expiresAt) {
        this.tokenId = tokenId;
        this.expiresAt = expiresAt;
    }
}
