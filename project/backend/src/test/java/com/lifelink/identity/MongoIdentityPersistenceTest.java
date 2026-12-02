package com.lifelink.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifelink.common.MongoRateLimitStore;
import com.lifelink.common.RateLimitStore;
import com.lifelink.persistence.mongo.MongoPersistenceConfiguration;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataMongoTest
@Import({MongoPersistenceConfiguration.class, MongoSequenceGenerator.class,
        MongoUserRepositoryAdapter.class, MongoRefreshTokenRepositoryAdapter.class,
        MongoLoginAttemptRepositoryAdapter.class, MongoLoginAttemptRecorder.class,
        MongoAccessTokenRevocationStore.class, MongoRateLimitStore.class})
@ActiveProfiles("mongodb")
@TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers(disabledWithoutDocker = true)
class MongoIdentityPersistenceTest {

    @Container
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.14");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired private UserRepository userRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private LoginAttemptRepository loginAttemptRepository;
    @Autowired private LoginAttemptRecorder loginAttemptRecorder;
    @Autowired private AccessTokenRevocationStore accessTokenRevocations;
    @Autowired private RateLimitStore rateLimitStore;
    @Autowired private MongoTemplate mongoTemplate;

    @Test
    void persistsRefreshTokenRevocation() {
        User user = userRepository.save(new User("token-" + UUID.randomUUID() + "@example.test",
                "encoded-password", "Mongo Token User", null, User.Status.ACTIVE, Set.of(Role.DONOR)));
        RefreshToken created = refreshTokenRepository.save(new RefreshToken(
                user, UUID.randomUUID().toString(), Instant.now().plusSeconds(3600)));

        Instant revokedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        RefreshToken revoked = refreshTokenRepository.findByTokenHash(created.getTokenHash()).orElseThrow();
        revoked.revoke(revokedAt);
        refreshTokenRepository.save(revoked);

        assertThat(refreshTokenRepository.findByTokenHash(created.getTokenHash()).orElseThrow().getRevokedAt())
                .isEqualTo(revokedAt);
    }

    @Test
    void persistsAccessTokenRevocationUntilExpiry() {
        Instant now = Instant.now();
        String tokenId = UUID.randomUUID().toString();
        accessTokenRevocations.revoke(tokenId, now.plusSeconds(60), now);

        assertThat(accessTokenRevocations.isRevoked(tokenId, now)).isTrue();
        assertThat(accessTokenRevocations.isRevoked(tokenId, now.plusSeconds(61))).isFalse();
    }

    @Test
    void sharesAtomicRateLimitBucketsAcrossStoreInstances() throws Exception {
        int attempts = 50;
        int limit = 5;
        String identity = "shared-" + UUID.randomUUID();
        Instant now = Instant.now();
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        try {
            List<Future<Boolean>> results = new ArrayList<>(attempts);
            for (int i = 0; i < attempts; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return rateLimitStore.tryAcquire("test", identity, limit, Duration.ofMinutes(1), now);
                }));
            }
            ready.await();
            start.countDown();
            long accepted = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) accepted++;
            }
            assertThat(accepted).isEqualTo(limit);
        } finally {
            executor.shutdownNow();
        }

        MongoRateLimitStore secondStore = new MongoRateLimitStore(mongoTemplate);
        assertThat(secondStore.tryAcquire("test", identity, limit, Duration.ofMinutes(1), now)).isFalse();
        secondStore.release("test", identity, Duration.ofMinutes(1), now);
        assertThat(rateLimitStore.tryAcquire("test", identity, limit, Duration.ofMinutes(1), now)).isTrue();
    }

    @Test
    void serializesConcurrentFailuresAndLocksAtTheThreshold() throws Exception {
        String email = "attempt-" + UUID.randomUUID() + "@example.test";
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Duration lockDuration = Duration.ofMinutes(10);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        try {
            List<Future<?>> failures = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                failures.add(executor.submit(() ->
                        loginAttemptRecorder.recordFailure(email, now, 50, lockDuration)));
            }
            for (Future<?> failure : failures) {
                failure.get();
            }
        } finally {
            executor.shutdownNow();
        }

        LoginAttempt attempt = loginAttemptRepository.findByEmail(email).orElseThrow();
        assertThat(attempt.getFailedCount()).isZero();
        assertThat(attempt.getLockedUntil()).isEqualTo(now.plus(lockDuration));
        assertThat(attempt.isLocked(now)).isTrue();

        loginAttemptRecorder.clear(email);
        LoginAttempt cleared = loginAttemptRepository.findByEmail(email).orElseThrow();
        assertThat(cleared.getFailedCount()).isZero();
        assertThat(cleared.getLockedUntil()).isNull();
    }
}
