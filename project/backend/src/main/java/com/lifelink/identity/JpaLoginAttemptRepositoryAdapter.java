package com.lifelink.identity;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaLoginAttemptRepositoryAdapter implements LoginAttemptRepository {
    private final JpaLoginAttemptDataRepository repository;

    public JpaLoginAttemptRepositoryAdapter(JpaLoginAttemptDataRepository repository) {
        this.repository = repository;
    }

    @Override public Optional<LoginAttempt> findByEmail(String email) {
        return repository.findByEmail(email);
    }

    @Override public Optional<LoginAttempt> findByEmailForUpdate(String email) {
        return repository.findByEmailForUpdate(email);
    }

    @Override public LoginAttempt save(LoginAttempt attempt) { return repository.save(attempt); }
    @Override public LoginAttempt saveAndFlush(LoginAttempt attempt) {
        return repository.saveAndFlush(attempt);
    }

    @Override
    public void recordFailure(String email, Instant now, int threshold, Duration lockDuration) {
        LoginAttempt attempt = repository.findByEmailForUpdate(email)
                .orElseGet(() -> new LoginAttempt(email));
        attempt.registerFailure(now, threshold, lockDuration);
        try {
            repository.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException firstAttemptRace) {
            LoginAttempt existing = repository.findByEmailForUpdate(email)
                    .orElseThrow(() -> firstAttemptRace);
            existing.registerFailure(now, threshold, lockDuration);
            repository.saveAndFlush(existing);
        }
    }

    @Override
    public void clear(String email) {
        repository.findByEmailForUpdate(email).ifPresent(attempt -> {
            attempt.clear();
            repository.save(attempt);
        });
    }
}
