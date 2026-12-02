package com.lifelink.reservation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.common.exception.BusinessRuleViolationException;
import com.lifelink.common.exception.ConcurrencyConflictException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** MongoDB equivalent of the SQL idempotency ledger, sharing the existing service contract. */
@Service
@Profile("mongodb")
public class MongoIdempotency implements IdempotencyStore {
    private final MongoTemplate mongo;
    private final ObjectMapper objectMapper;

    public MongoIdempotency(MongoTemplate mongo, ObjectMapper objectMapper) {
        this.mongo = mongo;
        this.objectMapper = objectMapper;
    }

    @Override
    public <T> T execute(String scope, String key, String hash, Class<T> responseType,
                         java.util.function.Supplier<T> work) {
        if (scope == null || scope.isBlank() || key == null || key.isBlank()) {
            throw new BusinessRuleViolationException("Idempotency key is required");
        }
        String canonicalKey = key.trim();
        MongoIdempotencyRecord record = find(scope, canonicalKey);
        if (record != null) return replay(record, hash, responseType, scope);

        Instant now = Instant.now();
        String recordId = ReservationService.Idempotency.fingerprint(scope, canonicalKey);
        try {
            mongo.insert(new MongoIdempotencyRecord(recordId, scope, canonicalKey, hash, now));
        } catch (DuplicateKeyException duplicateClaim) {
            // A simultaneous first claim is retried by the caller; an errored transaction
            // must not continue after MongoDB has marked its transaction as aborted.
            throw new ConcurrencyConflictException("Idempotency key is already being processed; retry the request");
        }

        T response = work.get();
        try {
            String json = objectMapper.writeValueAsString(response);
            MongoIdempotencyRecord claimed = mongo.findById(recordId, MongoIdempotencyRecord.class);
            if (claimed == null) {
                throw new ConcurrencyConflictException("Idempotency claim changed concurrently; retry the request");
            }
            claimed.complete(json, Instant.now(), Instant.now().plus(30, ChronoUnit.DAYS));
            mongo.save(claimed);
            return response;
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Idempotency response could not be serialized", ex);
        }
    }

    private MongoIdempotencyRecord find(String scope, String key) {
        return mongo.findOne(Query.query(Criteria.where("scope").is(scope).and("key").is(key)),
                MongoIdempotencyRecord.class);
    }

    private <T> T replay(MongoIdempotencyRecord record, String hash, Class<T> responseType, String scope) {
        if (!hash.equals(record.getRequestHash())) {
            throw new BusinessRuleViolationException("Idempotency key was used for a different " + scope);
        }
        if (!"COMPLETED".equals(record.getStatus()) || record.getResponseJson() == null) {
            throw new ConcurrencyConflictException("A request with this idempotency key is still in progress; retry");
        }
        try {
            return objectMapper.readValue(record.getResponseJson(), responseType);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored idempotency response could not be read", ex);
        }
    }
}
