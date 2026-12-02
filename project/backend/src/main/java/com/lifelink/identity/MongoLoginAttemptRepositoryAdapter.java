package com.lifelink.identity;

import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoLoginAttemptRepositoryAdapter implements LoginAttemptRepository {
    private final MongoLoginAttemptDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final MongoSequenceGenerator sequenceGenerator;

    public MongoLoginAttemptRepositoryAdapter(MongoLoginAttemptDataRepository repository,
                                              MongoTemplate mongoTemplate,
                                              MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override public Optional<LoginAttempt> findByEmail(String email) {
        return repository.findByEmail(normalize(email)).map(LoginAttemptDocument::toDomain);
    }

    @Override public Optional<LoginAttempt> findByEmailForUpdate(String email) {
        return findByEmail(email);
    }

    @Override
    public LoginAttempt save(LoginAttempt attempt) {
        if (attempt.getId() == null) {
            attempt.restoreMongoState(sequenceGenerator.next(LoginAttempt.class.getName()),
                    attempt.getFailedCount(), attempt.getLockedUntil());
        }
        repository.save(LoginAttemptDocument.fromDomain(attempt));
        return attempt;
    }

    @Override public LoginAttempt saveAndFlush(LoginAttempt attempt) { return save(attempt); }

    @Override
    public void recordFailure(String email, Instant now, int threshold, Duration lockDuration) {
        String normalizedEmail = normalize(email);
        while (true) {
            LoginAttemptDocument current = repository.findByEmail(normalizedEmail).orElse(null);
            if (current == null) {
                LoginAttempt initial = new LoginAttempt(normalizedEmail);
                try {
                    save(initial);
                } catch (DuplicateKeyException concurrentFirstFailure) {
                    // Retry against the row inserted by the concurrent request.
                }
                continue;
            }

            LoginAttempt updated = current.toDomain();
            updated.registerFailure(now, threshold, lockDuration);
            Query compareAndSet = Query.query(Criteria.where("email").is(normalizedEmail)
                    .and("failedCount").is(current.getFailedCount())
                    .and("lockedUntil").is(current.getLockedUntil()));
            Update state = new Update()
                    .set("failedCount", updated.getFailedCount())
                    .set("lockedUntil", updated.getLockedUntil());
            if (mongoTemplate.updateFirst(compareAndSet, state, LoginAttemptDocument.class)
                    .getMatchedCount() == 1) {
                return;
            }
        }
    }

    @Override
    public void clear(String email) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("email").is(normalize(email))),
                new Update().set("failedCount", 0).set("lockedUntil", null),
                LoginAttemptDocument.class);
    }

    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
