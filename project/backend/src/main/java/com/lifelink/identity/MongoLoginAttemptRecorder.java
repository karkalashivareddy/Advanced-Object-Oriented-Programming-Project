package com.lifelink.identity;

import java.time.Duration;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("mongodb")
class MongoLoginAttemptRecorder extends LoginAttemptRecorder {
    MongoLoginAttemptRecorder(LoginAttemptRepository repository) {
        super(repository);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    boolean isLocked(String email, Instant now) {
        return super.isLocked(email, now);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void recordFailure(String email, Instant now, int threshold, Duration lockDuration) {
        super.recordFailure(email, now, threshold, lockDuration);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void clear(String email) {
        super.clear(email);
    }
}
