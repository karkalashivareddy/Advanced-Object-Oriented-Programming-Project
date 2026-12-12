package com.lifelink.persistence.mongo;

import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MongoSequenceGenerator {
    private final MongoTemplate mongoTemplate;

    public MongoSequenceGenerator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Identifier counters are deliberately allocated outside the caller's transaction.
     * A transaction that updates a shared counter holds its write lock until commit,
     * causing unrelated concurrent operations to abort with MongoDB WriteConflict.
     * Gaps after a rolled-back business transaction are acceptable for surrogate IDs.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public long next(String sequenceName) {
        if (sequenceName == null || sequenceName.isBlank()) {
            throw new IllegalArgumentException("Sequence name is required");
        }
        Query query = Query.query(Criteria.where("_id").is(sequenceName));
        MongoSequence sequence;
        try {
            sequence = increment(query, true);
        } catch (DuplicateKeyException firstUseRace) {
            sequence = increment(query, false);
            if (sequence == null) {
                throw firstUseRace;
            }
        }
        return Objects.requireNonNull(sequence, "MongoDB did not return the updated identifier sequence")
                .getValue();
    }

    private MongoSequence increment(Query query, boolean upsert) {
        return mongoTemplate.findAndModify(
                query,
                new Update().inc("value", 1),
                FindAndModifyOptions.options().upsert(upsert).returnNew(true),
                MongoSequence.class);
    }
}
