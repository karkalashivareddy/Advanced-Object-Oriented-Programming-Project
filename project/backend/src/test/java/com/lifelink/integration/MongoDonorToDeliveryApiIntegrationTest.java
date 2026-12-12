package com.lifelink.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifelink.audit.AuditEventDocument;
import com.lifelink.dispatch.DispatchRepository;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.notification.NotificationService;
import com.lifelink.reservation.ReservationRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import tools.jackson.databind.JsonNode;

/**
 * Exercises the real HTTP/security/service/MongoDB path on a fresh replica set.
 * An explicitly selected local URI permits a Docker-free developer run, but only
 * against a loopback database named lifelink_e2e_*; CI starts its own container.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "lifelink.seed.enabled=true",
                "security.jwt.secret=MongoLifecycleTestSecretAtLeastThirtyTwoCharacters",
                "spring.data.mongodb.auto-index-creation=true"
        })
@AutoConfigureTestRestTemplate
@ActiveProfiles("mongodb")
class MongoDonorToDeliveryApiIntegrationTest {
    private static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.50");
    private static boolean startedContainer;

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        String local = System.getenv("LIFELINK_E2E_MONGO_URI");
        if (local != null && !local.isBlank()) {
            if (!local.matches("mongodb://(?:127\\.0\\.0\\.1|localhost):\\d+/lifelink_e2e_[A-Za-z0-9_]+\\?replicaSet=[A-Za-z0-9_]+")) {
                throw new IllegalArgumentException("LIFELINK_E2E_MONGO_URI must select a loopback disposable lifelink_e2e_* replica-set database");
            }
            registry.add("spring.mongodb.uri", () -> local);
            return;
        }
        mongo.start();
        startedContainer = true;
        registry.add("spring.mongodb.uri", () -> mongo.getReplicaSetUrl("lifelink_e2e"));
    }

    @AfterAll
    static void stopOwnedContainer() {
        if (startedContainer) mongo.stop();
    }

    @Autowired private TestRestTemplate rest;
    @Autowired private MongoTemplate mongoTemplate;
    @Autowired private BloodUnitRepository units;
    @Autowired private EmergencyRequestRepository requests;
    @Autowired private ReservationRepository reservations;
    @Autowired private DispatchRepository dispatches;
    @Autowired private NotificationService notifications;

    @Test
    void donorToDeliveryPersistsEveryGateAndRejectsUnsafeTransitions() {
        String admin = login("admin@lifelink.local", "Admin@123!");
        String bank = login("bank@lifelink.local", "Bank@123!");
        String hospital = login("hospital@lifelink.local", "Hospital@123!");
        JsonNode organizations = get("/api/v1/organizations?size=20", admin).get("data").get("content");
        long bankId = organizationId(organizations, "BLOOD_BANK");
        long hospitalId = organizationId(organizations, "HOSPITAL");

        String email = "mongo-journey-" + UUID.randomUUID() + "@example.test";
        JsonNode registered = post("/api/v1/auth/register", Map.of(
                "email", email, "password", "TestDonor@123!", "fullName", "Synthetic Journey Donor"),
                null, null).get("data");
        String donor = registered.get("accessToken").asText();
        long donorUserId = registered.get("user").get("id").asLong();
        JsonNode profile = post("/api/v1/donors", Map.of(
                "bloodGroup", "O_POSITIVE", "dateOfBirth", "1995-01-01",
                "city", "Test City", "state", "Test State"), donor, null).get("data");
        long donorId = profile.get("id").asLong();
        assertThat(profile.get("userId").asLong()).isEqualTo(donorUserId);

        JsonNode appointment = post("/api/v1/donors/" + donorId + "/appointments", Map.of(
                "organizationId", bankId,
                "scheduledAt", Instant.now().plus(Duration.ofDays(1)).toString(),
                "notes", "Synthetic lifecycle test"), bank, null).get("data");
        long appointmentId = appointment.get("id").asLong();
        assertThat(post("/api/v1/donors/appointments/" + appointmentId,
                Map.of("action", "CONFIRM"), bank, null, HttpMethod.PATCH)
                .get("data").get("status").asText()).isEqualTo("CONFIRMED");

        JsonNode donation = post("/api/v1/donations", Map.of(
                "donorId", donorId, "organizationId", bankId, "appointmentId", appointmentId,
                "notes", "Synthetic unit"), bank, null).get("data");
        long donationId = donation.get("id").asLong();
        assertStatus(409, "/api/v1/donations/" + donationId + "/approve",
                Map.of("components", List.of("WHOLE_BLOOD")), bank, null);
        assertThat(post("/api/v1/donations/" + donationId + "/screen",
                Map.of("passed", true, "notes", "Synthetic passing screening"), bank, null)
                .get("data").get("status").asText()).isEqualTo("SCREENED");
        assertThat(post("/api/v1/donations/" + donationId + "/approve",
                Map.of("components", List.of("WHOLE_BLOOD")), bank, null)
                .get("data").get("status").asText()).isEqualTo("APPROVED");
        JsonNode createdUnits = get("/api/v1/donations/" + donationId + "/units", bank).get("data");
        assertThat(createdUnits.size()).isEqualTo(1);
        long unitId = createdUnits.get(0).get("id").asLong();
        assertThat(createdUnits.get(0).get("status").asText()).isEqualTo("QUARANTINED");

        JsonNode request = post("/api/v1/emergency-requests", Map.of(
                "organizationId", hospitalId, "patientRef", "SYNTHETIC-" + UUID.randomUUID(),
                "bloodGroup", "O_POSITIVE", "componentType", "WHOLE_BLOOD", "quantity", 1,
                "priority", "URGENT", "requiredBy", Instant.now().plus(Duration.ofHours(2)).toString(),
                "reason", "Synthetic integration test"), hospital, null).get("data");
        long requestId = request.get("id").asLong();
        post("/api/v1/emergency-requests/" + requestId + "/verify", Map.of(), hospital, null);
        post("/api/v1/emergency-requests/" + requestId + "/approve", Map.of(), hospital, null);
        String allocationKey = "mongo-lifecycle-" + UUID.randomUUID();
        Map<String, Object> confirmation = Map.of(
                "requestId", requestId, "unitIds", List.of(unitId), "idempotencyKey", allocationKey);
        assertStatus(409, "/api/v1/allocations/confirm", confirmation, bank, allocationKey);

        assertThat(post("/api/v1/inventory/" + unitId + "/release", Map.of(), bank, null)
                .get("data").get("status").asText()).isEqualTo("AVAILABLE");
        JsonNode suggestion = post("/api/v1/allocations/suggestions",
                Map.of("requestId", requestId), bank, null).get("data");
        assertThat(suggestion.get("humanApprovalRequired").asBoolean()).isTrue();
        String usableKey = "mongo-lifecycle-available-" + UUID.randomUUID();
        Map<String, Object> usableConfirmation = Map.of(
                "requestId", requestId, "unitIds", List.of(unitId), "idempotencyKey", usableKey);
        JsonNode allocation = post("/api/v1/allocations/confirm",
                usableConfirmation, bank, usableKey).get("data");
        long reservationId = allocation.get("reservations").get(0).get("id").asLong();
        assertThat(post("/api/v1/allocations/confirm", usableConfirmation, bank, usableKey)
                .get("data").get("reservations").get(0).get("id").asLong()).isEqualTo(reservationId);
        assertThat(units.findById(unitId).orElseThrow().getStatus().name()).isEqualTo("RESERVED");
        assertThat(reservations.findById(reservationId)).isPresent();
        assertThat(requests.findById(requestId).orElseThrow().getStatus().name()).isEqualTo("RESERVED");

        post("/api/v1/reservations/" + reservationId + "/confirm", Map.of(), hospital, null);
        assertStatus(403, "/api/v1/dispatches",
                Map.of("reservationId", reservationId, "assignedStaff", "Unauthorized donor"),
                donor, "denied-" + UUID.randomUUID());
        String dispatchKey = "mongo-dispatch-" + UUID.randomUUID();
        JsonNode dispatch = post("/api/v1/dispatches", Map.of(
                "reservationId", reservationId, "assignedStaff", "Synthetic courier"),
                bank, dispatchKey).get("data");
        long dispatchId = dispatch.get("id").asLong();
        assertThat(post("/api/v1/dispatches", Map.of(
                "reservationId", reservationId, "assignedStaff", "Synthetic courier"),
                bank, dispatchKey).get("data").get("id").asLong()).isEqualTo(dispatchId);
        post("/api/v1/dispatches/" + dispatchId + "/depart", Map.of(), bank, null);
        JsonNode delivered = post("/api/v1/dispatches/" + dispatchId + "/deliver",
                Map.of("recipientName", "Synthetic receiving staff"), bank, null).get("data");
        assertThat(delivered.get("status").asText()).isEqualTo("DELIVERED");
        assertStatus(409, "/api/v1/dispatches/" + dispatchId + "/deliver",
                Map.of("recipientName", "Synthetic receiving staff"), bank, null);

        assertThat(units.findById(unitId).orElseThrow().getStatus().name()).isEqualTo("DELIVERED");
        assertThat(dispatches.findById(dispatchId).orElseThrow().getStatus().name()).isEqualTo("DELIVERED");
        assertThat(requests.findById(requestId).orElseThrow().getStatus().name()).isEqualTo("FULFILLED");
        assertThat(mongoTemplate.count(Query.query(Criteria.where("action").is("DISPATCH_DELIVER")
                .and("targetId").is(dispatch.get("publicId").asText())), AuditEventDocument.class))
                .isEqualTo(1);
        assertThat(get("/api/v1/notifications?size=100", bank).get("data").get("content").toString())
                .contains("Delivery confirmed");
        notifications.processOutbox();
        assertThat(mongoTemplate.getCollection("outbox_events").countDocuments()).isPositive();
    }

    @Test
    void failedScreeningCannotCreateOrReleaseInventory() {
        String bank = login("bank@lifelink.local", "Bank@123!");
        String donor = post("/api/v1/auth/register", Map.of(
                "email", "rejected-journey-" + UUID.randomUUID() + "@example.test",
                "password", "TestDonor@123!", "fullName", "Synthetic Rejected Donor"),
                null, null).get("data").get("accessToken").asText();
        long donorId = post("/api/v1/donors", Map.of(
                "bloodGroup", "O_POSITIVE", "dateOfBirth", "1995-01-01"), donor, null)
                .get("data").get("id").asLong();
        long bankId = organizationId(get("/api/v1/organizations?size=20", bank)
                .get("data").get("content"), "BLOOD_BANK");
        long appointmentId = post("/api/v1/donors/" + donorId + "/appointments", Map.of(
                "organizationId", bankId,
                "scheduledAt", Instant.now().plus(Duration.ofDays(1)).toString()), bank, null)
                .get("data").get("id").asLong();
        long donationId = post("/api/v1/donations", Map.of(
                "donorId", donorId, "organizationId", bankId, "appointmentId", appointmentId),
                bank, null).get("data").get("id").asLong();

        assertThat(post("/api/v1/donations/" + donationId + "/screen",
                Map.of("passed", false, "notes", "Synthetic failed screening"), bank, null)
                .get("data").get("status").asText()).isEqualTo("REJECTED");
        assertStatus(409, "/api/v1/donations/" + donationId + "/approve",
                Map.of("components", List.of("WHOLE_BLOOD")), bank, null);
        assertThat(get("/api/v1/donations/" + donationId + "/units", bank).get("data").size())
                .isZero();
    }

    @Test
    void fiftyCompetingAllocationsCreateExactlyOneActiveReservation() throws Exception {
        String admin = login("admin@lifelink.local", "Admin@123!");
        String bank = login("bank@lifelink.local", "Bank@123!");
        String hospital = login("hospital@lifelink.local", "Hospital@123!");
        JsonNode organizations = get("/api/v1/organizations?size=20", admin).get("data").get("content");
        long bankId = organizationId(organizations, "BLOOD_BANK");
        long hospitalId = organizationId(organizations, "HOSPITAL");
        long unitId = post("/api/v1/inventory", Map.of(
                "organizationId", bankId,
                "unitNumber", "LL-RACE-" + UUID.randomUUID(),
                "bloodGroup", "O_POSITIVE", "componentType", "WHOLE_BLOOD",
                "collectedAt", Instant.now().minus(Duration.ofHours(6)).toString(),
                "expiresAt", Instant.now().plus(Duration.ofDays(35)).toString(),
                "storageLocation", "SYNTHETIC-TEST"), bank, null).get("data").get("id").asLong();
        post("/api/v1/inventory/" + unitId + "/release", Map.of(), bank, null);
        long requestId = post("/api/v1/emergency-requests", Map.of(
                "organizationId", hospitalId, "patientRef", "RACE-" + UUID.randomUUID(),
                "bloodGroup", "O_POSITIVE", "componentType", "WHOLE_BLOOD", "quantity", 1,
                "priority", "URGENT", "requiredBy", Instant.now().plus(Duration.ofHours(2)).toString(),
                "reason", "Synthetic 50 contender test"), hospital, null).get("data").get("id").asLong();
        post("/api/v1/emergency-requests/" + requestId + "/verify", Map.of(), hospital, null);
        post("/api/v1/emergency-requests/" + requestId + "/approve", Map.of(), hospital, null);

        CountDownLatch ready = new CountDownLatch(50);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(50);
        try {
            List<Future<Integer>> contenders = new ArrayList<>();
            for (int attempt = 0; attempt < 50; attempt++) {
                contenders.add(executor.submit(() -> {
                    String key = "race-" + UUID.randomUUID();
                    ready.countDown();
                    start.await();
                    ResponseEntity<JsonNode> response = rest.exchange("/api/v1/allocations/confirm",
                            HttpMethod.POST, new HttpEntity<>(Map.of(
                                    "requestId", requestId, "unitIds", List.of(unitId),
                                    "idempotencyKey", key), headers(bank, key)), JsonNode.class);
                    return response.getStatusCode().value();
                }));
            }
            assertThat(ready.await(30, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> contender : contenders) statuses.add(contender.get(30, TimeUnit.SECONDS));
            assertThat(statuses.stream().filter(status -> status == 200).count()).isEqualTo(1);
            assertThat(statuses.stream().filter(status -> status == 409).count()).isEqualTo(49);
            assertThat(reservations.findByRequestId(requestId)).hasSize(1);
            long reservationId = reservations.findByRequestId(requestId).getFirst().getId();
            assertThat(units.findById(unitId).orElseThrow().getStatus().name()).isEqualTo("RESERVED");
            assertThat(units.findById(unitId).orElseThrow().getActiveReservationId()).isEqualTo(reservationId);
            assertThat(mongoTemplate.getCollection("reservations").countDocuments(
                    new org.bson.Document("bloodUnitId", unitId).append("status", "ACTIVE"))).isEqualTo(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private String login(String email, String password) {
        return post("/api/v1/auth/login", Map.of("email", email, "password", password),
                null, null).get("data").get("accessToken").asText();
    }

    private long organizationId(JsonNode rows, String type) {
        for (JsonNode row : rows) {
            if (type.equals(row.get("type").asText())) return row.get("id").asLong();
        }
        throw new AssertionError("Missing seeded organization type " + type);
    }

    private JsonNode get(String path, String token) {
        ResponseEntity<JsonNode> response = rest.exchange(path, HttpMethod.GET,
                new HttpEntity<>(headers(token, null)), JsonNode.class);
        assertThat(response.getStatusCode().value()).as(path).isEqualTo(200);
        return response.getBody();
    }

    private JsonNode post(String path, Object body, String token, String key) {
        return post(path, body, token, key, HttpMethod.POST);
    }

    private JsonNode post(String path, Object body, String token, String key, HttpMethod method) {
        ResponseEntity<JsonNode> response = rest.exchange(path, method,
                new HttpEntity<>(body, headers(token, key)), JsonNode.class);
        assertThat(response.getStatusCode().value()).as(path).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("success").asBoolean()).isTrue();
        return response.getBody();
    }

    private void assertStatus(int expected, String path, Object body, String token, String key) {
        ResponseEntity<JsonNode> response = rest.exchange(path, HttpMethod.POST,
                new HttpEntity<>(body, headers(token, key)), JsonNode.class);
        assertThat(response.getStatusCode().value()).as(path).isEqualTo(expected);
    }

    private HttpHeaders headers(String token, String key) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) headers.setBearerAuth(token);
        if (key != null) headers.set("Idempotency-Key", key);
        return headers;
    }
}
