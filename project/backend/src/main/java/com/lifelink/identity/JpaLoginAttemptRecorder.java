package com.lifelink.identity;

import java.time.Duration;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!mongodb")
class JpaLoginAttemptRecorder extends LoginAttemptRecorder {
    JpaLoginAttemptRecorder(LoginAttemptRepository repository) {
        super(repository);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    boolean isLocked(String email, Instant now) {
        return super.isLocked(email, now);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void recordFailure(String email, Instant now, int threshold, Duration lockDuration) {
        super.recordFailure(email, now, threshold, lockDuration);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void clear(String email) {
        super.clear(email);
    }
}
