package com.lifelink.persistence.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import com.lifelink.dispatch.Dispatch;
import com.lifelink.dispatch.DispatchRepository;
import com.lifelink.dispatch.MongoDispatchRepositoryAdapter;
import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.emergency.MongoEmergencyRequestRepositoryAdapter;
import com.lifelink.inventory.BloodUnit;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.inventory.MongoBloodUnitRepositoryAdapter;
import com.lifelink.organization.MongoOrganizationRepositoryAdapter;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import com.lifelink.reservation.MongoReservationRepositoryAdapter;
import com.lifelink.reservation.Reservation;
import com.lifelink.reservation.ReservationRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataMongoTest
@Import({MongoSequenceGenerator.class,
        MongoOrganizationRepositoryAdapter.class, MongoBloodUnitRepositoryAdapter.class,
        MongoEmergencyRequestRepositoryAdapter.class, MongoReservationRepositoryAdapter.class,
        MongoDispatchRepositoryAdapter.class})
@ActiveProfiles("mongodb")
@TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers(disabledWithoutDocker = true)
class MongoInventoryLifecycleIntegrationTest {
    @Container
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.14");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired private OrganizationRepository organizations;
    @Autowired private BloodUnitRepository units;
    @Autowired private EmergencyRequestRepository requests;
    @Autowired private ReservationRepository reservations;
    @Autowired private DispatchRepository dispatches;

    @Test
    void onlyOneConcurrentWriterCanClaimAnAvailableUnit() throws Exception {
        Organization supplier = saveOrganization();
        BloodUnit unit = availableUnit(supplier, "race-" + UUID.randomUUID());
        units.save(unit);
        int attempts = 50;
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        try {
            List<Future<Boolean>> claims = new ArrayList<>(attempts);
            for (long reservationId = 101; reservationId < 101 + attempts; reservationId++) {
                long attemptReservationId = reservationId;
                claims.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return units.reserveIfAvailable(unit, attemptReservationId, Instant.now());
                }));
            }
            ready.await();
            start.countDown();
            List<Boolean> results = new ArrayList<>(attempts);
            for (Future<Boolean> claim : claims) results.add(claim.get());
            assertThat(results.stream().filter(Boolean::booleanValue).count()).isEqualTo(1);
            BloodUnit persisted = units.findById(unit.getId()).orElseThrow();
            assertThat(persisted.getStatus()).isEqualTo(BloodUnit.Status.RESERVED);
            assertThat(persisted.getActiveReservationId()).isBetween(101L, 100L + attempts);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void persistsReservationDispatchAndDeliveryTransitions() {
        Organization supplier = saveOrganization();
        Organization hospital = saveOrganization();
        BloodUnit unit = availableUnit(supplier, "life-" + UUID.randomUUID());
        units.save(unit);

        EmergencyRequest request = new EmergencyRequest("REQ-" + UUID.randomUUID(), hospital, null,
                BloodGroup.O_POSITIVE, ComponentType.WHOLE_BLOOD, 1, EmergencyRequest.Priority.URGENT,
                Instant.now().plusSeconds(3600), "integration lifecycle", 1L);
        request.verify(2L);
        request.approve(2L);
        request.markAllocating();
        request.markReserved();
        requests.save(request);

        Reservation reservation = reservations.save(new Reservation(unit, request, hospital,
                Instant.now().plusSeconds(1800), "reserve-" + UUID.randomUUID()));
        Instant now = Instant.now();
        assertThat(units.reserveIfAvailable(unit, reservation.getId(), now)).isTrue();
        reservations.markActiveUnit(reservation.getId());

        reservations.clearActiveUnit(reservation);
        reservation.confirm(Instant.now());
        reservations.save(reservation);
        Dispatch dispatch = dispatches.save(new Dispatch(reservation, request, supplier,
                "Integration staff", "dispatch-" + UUID.randomUUID()));
        dispatch.depart();
        dispatches.save(dispatch);
        unit.dispatch();
        unit.clearReservation();
        units.save(unit);
        request.markInTransit();
        requests.save(request);

        dispatch.deliver("Hospital recipient");
        dispatches.save(dispatch);
        unit.deliver();
        units.save(unit);
        request.fulfil();
        requests.save(request);

        assertThat(reservations.findById(reservation.getId()).orElseThrow().getStatus())
                .isEqualTo(Reservation.Status.CONFIRMED);
        assertThat(dispatches.findById(dispatch.getId()).orElseThrow().getStatus())
                .isEqualTo(Dispatch.Status.DELIVERED);
        assertThat(dispatches.findById(dispatch.getId()).orElseThrow().getRecipientName())
                .isEqualTo("Hospital recipient");
        assertThat(units.findById(unit.getId()).orElseThrow().getStatus()).isEqualTo(BloodUnit.Status.DELIVERED);
        assertThat(requests.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(EmergencyRequest.Status.FULFILLED);
    }

    private Organization saveOrganization() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return organizations.save(new Organization("Mongo Org " + suffix, Organization.Type.HOSPITAL,
                "REG-" + suffix, "City", "State", "mongo-" + suffix + "@example.test", "123", null));
    }

    private BloodUnit availableUnit(Organization organization, String unitNumber) {
        Instant collectedAt = Instant.now().minusSeconds(60);
        BloodUnit unit = new BloodUnit(unitNumber, BloodGroup.O_POSITIVE, ComponentType.WHOLE_BLOOD,
                collectedAt, collectedAt.plusSeconds(86400), "RACK-1", organization, null);
        unit.release(Instant.now());
        return unit;
    }
}
