package com.lifelink.identity;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public interface LoginAttemptRepository {
    Optional<LoginAttempt> findByEmail(String email);
    Optional<LoginAttempt> findByEmailForUpdate(String email);
    LoginAttempt save(LoginAttempt attempt);
    LoginAttempt saveAndFlush(LoginAttempt attempt);
    void recordFailure(String email, Instant now, int threshold, Duration lockDuration);
    void clear(String email);
}
