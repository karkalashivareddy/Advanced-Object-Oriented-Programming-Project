package com.lifelink.common;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("rate_limit_buckets")
public class MongoRateLimitBucket {
    @Id private String id;
    private int count;
    @Indexed(name = "ttl_rate_limit_buckets", expireAfter = "0s")
    private Instant expiresAt;

    protected MongoRateLimitBucket() {
    }

    MongoRateLimitBucket(String id, int count, Instant expiresAt) {
        this.id = id;
        this.count = count;
        this.expiresAt = expiresAt;
    }
}
