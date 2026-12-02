package com.lifelink.persistence.mongo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.analytics.AnalyticsReadRepository;
import com.lifelink.analytics.MongoAnalyticsReadRepository;
import com.lifelink.audit.AuditEvent;
import com.lifelink.audit.AuditEventRepository;
import com.lifelink.audit.MongoAuditEventRepositoryAdapter;
import com.lifelink.common.BloodGroup;
import com.lifelink.common.exception.BusinessRuleViolationException;
import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.identity.MongoUserRepositoryAdapter;
import com.lifelink.identity.Role;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.notification.MongoNotificationRepositoryAdapter;
import com.lifelink.notification.MongoOutboxEventRepositoryAdapter;
import com.lifelink.notification.Notification;
import com.lifelink.notification.NotificationRepository;
import com.lifelink.notification.OutboxEvent;
import com.lifelink.notification.OutboxEventRepository;
import com.lifelink.reservation.MongoIdempotency;
import com.lifelink.reservation.IdempotencyStore;
import com.lifelink.reservation.ReservationService;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataMongoTest
@Import({MongoSequenceGenerator.class,
        MongoUserRepositoryAdapter.class, MongoNotificationRepositoryAdapter.class,
        MongoOutboxEventRepositoryAdapter.class, MongoAuditEventRepositoryAdapter.class,
        MongoAnalyticsReadRepository.class, MongoIdempotency.class,
        MongoNotificationAuditAnalyticsIdempotencyIntegrationTest.JsonConfiguration.class})
@ActiveProfiles("mongodb")
@TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers(disabledWithoutDocker = true)
class MongoNotificationAuditAnalyticsIdempotencyIntegrationTest {
    @TestConfiguration
    static class JsonConfiguration {
        @Bean ObjectMapper objectMapper() { return new ObjectMapper(); }
    }

    @Container
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.14");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired private MongoTemplate mongoTemplate;
    @Autowired private UserRepository users;
    @Autowired private NotificationRepository notifications;
    @Autowired private OutboxEventRepository outbox;
    @Autowired private AuditEventRepository audits;
    @Autowired private AnalyticsReadRepository analytics;
    @Autowired private IdempotencyStore idempotency;
    @Test
    void persistsNotificationsAndAuditsWithSequenceIdsAndIndexes() {
        User user = users.save(new User("notify-" + UUID.randomUUID() + "@example.test",
                "hash", "Mongo Notifications", null, User.Status.ACTIVE, Set.of(Role.DONOR)));
        Notification notification = notifications.save(new Notification(user, "Title", "Body",
                "GENERAL", Notification.Channel.IN_APP));
        assertThat(notification.getId()).isPositive();
        assertThat(notifications.findByPublicId(notification.getPublicId())).isPresent();
        assertThat(notifications.countByUserIdAndReadAtIsNull(user.getId())).isEqualTo(1);
        assertThat(notifications.findAllByUserIdOrderByCreatedAtDesc(user.getId(), PageRequest.of(0, 5)))
                .hasSize(1);

        notification.markRead(Instant.now());
        notifications.save(notification);
        assertThat(notifications.countByUserIdAndReadAtIsNull(user.getId())).isZero();

        Long organizationId = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        AuditEvent saved = audits.save(new AuditEvent(user.getId(), organizationId, "UNIT_CREATED",
                "BloodUnit", "u-1", UUID.randomUUID().toString(), null, "SUCCESS"));
        assertThat(saved.getId()).isPositive();
        assertThat(audits.search(organizationId, user.getId(), "unit_create",
                Instant.now().minusSeconds(10), Instant.now().plusSeconds(10), PageRequest.of(0, 10)))
                .hasSize(1);
        assertThat(mongoTemplate.indexOps("notifications").getIndexInfo())
                .extracting(index -> index.getName())
                .contains("uq_notifications_public_id", "ix_notifications_user_created");
        assertThat(mongoTemplate.indexOps("audit_events").getIndexInfo())
                .extracting(index -> index.getName())
                .contains("ix_audit_org_time", "ix_audit_correlation");
    }

    @Test
    void deduplicatesOutboxEventsAndLeasesWorkAtomicallyWithExpiredLeaseRecovery() throws Exception {
        outbox.deleteAll();
        String eventId = UUID.randomUUID().toString();
        OutboxEvent first = outbox.save(new OutboxEvent(eventId, "topic", "{\"a\":1}"));
        OutboxEvent duplicate = outbox.save(new OutboxEvent(eventId, "topic", "{\"a\":1}"));
        assertThat(duplicate.getId()).isEqualTo(first.getId());
        assertThatThrownBy(() -> outbox.save(new OutboxEvent(eventId, "topic", "{\"a\":2}")))
                .isInstanceOf(IllegalStateException.class);

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<List<OutboxEvent>> left = workers.submit(
                    () -> outbox.claimDue(Instant.now(), Instant.now().plusSeconds(30), 1));
            Future<List<OutboxEvent>> right = workers.submit(
                    () -> outbox.claimDue(Instant.now(), Instant.now().plusSeconds(30), 1));
            assertThat(left.get().size() + right.get().size()).isEqualTo(1);
        } finally {
            workers.shutdownNow();
        }

        List<OutboxEvent> recovered = outbox.claimDue(Instant.now().plusSeconds(31),
                Instant.now().plusSeconds(60), 1);
        assertThat(recovered).hasSize(1);
        assertThat(recovered.get(0).getStatus()).isEqualTo(OutboxEvent.Status.PROCESSING);
        assertThat(mongoTemplate.indexOps("outbox_events").getIndexInfo())
                .extracting(index -> index.getName())
                .contains("uq_outbox_event_id", "ix_outbox_due", "ix_outbox_lease");
    }

    @Test
    void aggregatesOperationalMongoDocumentsRatherThanLoadingOrUsingJpaTables() {
        long organizationId = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        Instant expiry = Instant.now().plusSeconds(86400);
        mongoTemplate.insert(new Document("organization", new Document("id", organizationId))
                .append("unitNumber", UUID.randomUUID().toString())
                .append("bloodGroup", BloodGroup.O_POSITIVE.name())
                .append("status", "AVAILABLE").append("expiresAt", expiry), "blood_units");
        mongoTemplate.insert(new Document("organization", new Document("id", organizationId))
                .append("unitNumber", UUID.randomUUID().toString())
                .append("bloodGroup", BloodGroup.O_POSITIVE.name())
                .append("status", "AVAILABLE").append("expiresAt", expiry), "blood_units");
        mongoTemplate.insert(new Document("organization", new Document("id", organizationId))
                .append("unitNumber", UUID.randomUUID().toString())
                .append("bloodGroup", BloodGroup.A_NEGATIVE.name())
                .append("status", "RESERVED").append("expiresAt", expiry), "blood_units");
        mongoTemplate.insert(new Document("requestingOrganization", new Document("id", organizationId))
                .append("requestNumber", UUID.randomUUID().toString())
                .append("status", EmergencyRequest.Status.PENDING_VERIFICATION.name()), "emergency_requests");
        mongoTemplate.insert(new Document("requestingOrganization", new Document("id", organizationId))
                .append("requestNumber", UUID.randomUUID().toString())
                .append("status", EmergencyRequest.Status.APPROVED.name()), "emergency_requests");

        assertThat(analytics.countExpiring(organizationId, Instant.now().plusSeconds(172800))).isEqualTo(3);
        assertThat(analytics.inventoryByBloodGroup(organizationId).stream()
                .collect(java.util.stream.Collectors.toMap(row -> row[0], row -> row[1])))
                .containsEntry(BloodGroup.O_POSITIVE, 2L);
        assertThat(analytics.requestsByStatus(organizationId).stream()
                .collect(java.util.stream.Collectors.toMap(row -> row[0], row -> row[1])))
                .containsEntry(EmergencyRequest.Status.PENDING_VERIFICATION, 1L)
                .containsEntry(EmergencyRequest.Status.APPROVED, 1L);
    }

    @Test
    void replaysCompletedIdempotencyRecordsAndRejectsChangedRequests() {
        AtomicInteger executions = new AtomicInteger();
        String key = UUID.randomUUID().toString();
        String hash = ReservationService.Idempotency.fingerprint("request");
        String first = idempotency.execute("TEST", key, hash, String.class, () -> {
            executions.incrementAndGet();
            return "saved response";
        });
        String replay = idempotency.execute("TEST", key, hash, String.class, () -> {
            executions.incrementAndGet();
            return "wrong";
        });
        assertThat(first).isEqualTo("saved response");
        assertThat(replay).isEqualTo("saved response");
        assertThat(executions).hasValue(1);
        assertThatThrownBy(() -> idempotency.execute("TEST", key,
                ReservationService.Idempotency.fingerprint("changed"), String.class, () -> "wrong"))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThat(mongoTemplate.indexOps("idempotency_records").getIndexInfo())
                .extracting(index -> index.getName())
                .contains("uq_idempotency_scope_key", "ttl_idempotency_expiration");
    }
}
