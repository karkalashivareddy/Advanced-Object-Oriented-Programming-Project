package com.lifelink.reservation;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("idempotency_records")
@CompoundIndex(name = "uq_idempotency_scope_key", def = "{'scope': 1, 'key': 1}", unique = true)
public class MongoIdempotencyRecord {
    @Id private String id;
    private String scope;
    private String key;
    private String requestHash;
    private String status;
    private String responseJson;
    private Instant createdAt;
    private Instant completedAt;
    @Indexed(name = "ttl_idempotency_expiration", expireAfter = "0s")
    private Instant expiresAt;

    protected MongoIdempotencyRecord() { }

    MongoIdempotencyRecord(String id, String scope, String key, String requestHash, Instant now) {
        this.id = id;
        this.scope = scope;
        this.key = key;
        this.requestHash = requestHash;
        this.status = "ACTIVE";
        this.createdAt = now;
    }

    void complete(String responseJson, Instant now, Instant expiresAt) {
        this.status = "COMPLETED";
        this.responseJson = responseJson;
        this.completedAt = now;
        this.expiresAt = expiresAt;
    }

    String getRequestHash() { return requestHash; }
    String getStatus() { return status; }
    String getResponseJson() { return responseJson; }
}
