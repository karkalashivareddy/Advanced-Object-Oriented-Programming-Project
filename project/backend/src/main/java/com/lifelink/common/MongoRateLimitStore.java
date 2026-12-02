package com.lifelink.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

@Component
@Profile("mongodb")
public class MongoRateLimitStore implements RateLimitStore {
    private final MongoTemplate mongoTemplate;

    public MongoRateLimitStore(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override public boolean tryAcquire(String scope, String key, int limit, Duration window, Instant now) {
        if (scope == null || scope.isBlank() || key == null || key.isBlank() || limit < 1) {
            throw new IllegalArgumentException("Rate-limit scope, key, and positive limit are required");
        }
        long seconds = Math.max(1, window.toSeconds());
        long windowIndex = Math.floorDiv(now.getEpochSecond(), seconds);
        String bucketId = bucketId(scope, key, windowIndex);
        Instant expiresAt = Instant.ofEpochSecond((windowIndex + 1) * seconds);
        Query available = Query.query(Criteria.where("_id").is(bucketId).and("count").lt(limit));
        Update increment = new Update().inc("count", 1);
        if (incrementExisting(available, increment)) return true;

        try {
            mongoTemplate.insert(new MongoRateLimitBucket(bucketId, 1, expiresAt));
            return true;
        } catch (DuplicateKeyException concurrentInsert) {
            return incrementExisting(available, increment);
        }
    }

    @Override public void release(String scope, String key, Duration window, Instant now) {
        long seconds = Math.max(1, window.toSeconds());
        long windowIndex = Math.floorDiv(now.getEpochSecond(), seconds);
        Query active = Query.query(Criteria.where("_id").is(bucketId(scope, key, windowIndex))
                .and("count").gt(0));
        mongoTemplate.updateFirst(active, new Update().inc("count", -1), MongoRateLimitBucket.class);
    }

    private boolean incrementExisting(Query query, Update update) {
        MongoRateLimitBucket bucket = mongoTemplate.findAndModify(query, update,
                FindAndModifyOptions.options().returnNew(true), MongoRateLimitBucket.class);
        return bucket != null;
    }

    private String bucketId(String scope, String key, long windowIndex) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((scope + "\u001f" + key + "\u001f" + windowIndex).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
