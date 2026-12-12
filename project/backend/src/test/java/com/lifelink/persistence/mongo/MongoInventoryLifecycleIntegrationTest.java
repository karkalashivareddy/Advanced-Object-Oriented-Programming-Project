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
import com.lifelink.identity.MongoOrganizationMembershipRepositoryAdapter;
import com.lifelink.identity.MongoUserRepositoryAdapter;
import com.lifelink.identity.OrganizationMembership;
import com.lifelink.identity.OrganizationMembershipRepository;
import com.lifelink.identity.Role;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.reservation.MongoReservationRepositoryAdapter;
import com.lifelink.reservation.Reservation;
import com.lifelink.reservation.ReservationRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.PageRequest;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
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
        MongoDispatchRepositoryAdapter.class, MongoUserRepositoryAdapter.class,
        MongoOrganizationMembershipRepositoryAdapter.class})
@ActiveProfiles("mongodb")
@TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers(disabledWithoutDocker = true)
class MongoInventoryLifecycleIntegrationTest {
    @Container
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.50");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired private OrganizationRepository organizations;
    @Autowired private BloodUnitRepository units;
    @Autowired private EmergencyRequestRepository requests;
    @Autowired private ReservationRepository reservations;
    @Autowired private DispatchRepository dispatches;
    @Autowired private UserRepository users;
    @Autowired private OrganizationMembershipRepository memberships;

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
    void emergencyRequestPageAppliesTenantStatusPrioritySearchAndStableSortInMongo() {
        Organization hospital = saveOrganization();
        Organization otherHospital = saveOrganization();
        Instant earlier = Instant.now().plusSeconds(3600);
        Instant later = Instant.now().plusSeconds(7200);
        EmergencyRequest first = approvedRequest(hospital, earlier, "PAT-MONGO-MATCH");
        EmergencyRequest second = approvedRequest(hospital, later, "PAT-MONGO-MATCH");
        EmergencyRequest otherTenant = approvedRequest(otherHospital, earlier, "PAT-MONGO-MATCH");

        Page<EmergencyRequest> page = requests.findPageByOrganizations(List.of(hospital.getId()),
                EmergencyRequest.Status.APPROVED, EmergencyRequest.Priority.CRITICAL, "pat-mongo-match",
                PageRequest.of(0, 1, Sort.by(Sort.Order.asc("requiredBy"), Sort.Order.asc("id"))));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().getFirst().getId()).isEqualTo(first.getId());
        assertThat(page.getContent()).noneMatch(request -> request.getId().equals(otherTenant.getId()));
        assertThat(second.getId()).isNotEqualTo(first.getId());
    }

    @Test
    void reservationAndDispatchPagesApplyTenantFiltersAndBoundsInMongo() {
        Organization supplier = saveOrganization();
        Organization hospital = saveOrganization();
        Organization otherHospital = saveOrganization();
        Instant requiredBy = Instant.now().plusSeconds(7200);
        EmergencyRequest request = approvedRequest(hospital, requiredBy, "PAT-RES-PAGE");
        EmergencyRequest otherRequest = approvedRequest(otherHospital, requiredBy, "PAT-RES-OTHER");
        BloodUnit unitOne = availableUnit(supplier, "page-one-" + UUID.randomUUID());
        BloodUnit unitTwo = availableUnit(supplier, "page-two-" + UUID.randomUUID());
        BloodUnit unitOther = availableUnit(supplier, "page-other-" + UUID.randomUUID());
        units.save(unitOne);
        units.save(unitTwo);
        units.save(unitOther);
        Reservation first = reservations.save(new Reservation(unitOne, request, hospital,
                Instant.now().plusSeconds(1800), "page-res-" + UUID.randomUUID()));
        reservations.save(new Reservation(unitTwo, request, hospital,
                Instant.now().plusSeconds(2400), "page-res-" + UUID.randomUUID()));
        Reservation otherTenantReservation = reservations.save(new Reservation(unitOther, otherRequest, otherHospital,
                Instant.now().plusSeconds(1800), "page-res-" + UUID.randomUUID()));

        Page<Reservation> reservationPage = reservations.findPageByOrganizations(List.of(hospital.getId()),
                Reservation.Status.ACTIVE, hospital.getId(), null, request.getId(), null,
                PageRequest.of(0, 1, Sort.by(Sort.Order.asc("expiresAt"), Sort.Order.asc("id"))));
        assertThat(reservationPage.getTotalElements()).isEqualTo(2);
        assertThat(reservationPage.getContent()).hasSize(1).extracting(Reservation::getId).containsExactly(first.getId());
        assertThat(reservationPage.getContent()).noneMatch(value -> value.getId().equals(otherTenantReservation.getId()));

        Dispatch firstDispatch = dispatches.save(new Dispatch(first, request, supplier,
                "Page Staff Alpha", "page-dispatch-" + UUID.randomUUID()));
        Dispatch secondDispatch = dispatches.save(new Dispatch(otherTenantReservation, otherRequest, supplier,
                "Other Staff", "page-dispatch-" + UUID.randomUUID()));
        Page<Dispatch> dispatchPage = dispatches.findPageByOrganizations(List.of(supplier.getId()),
                Dispatch.Status.PREPARING, supplier.getId(), first.getId(), request.getId(), "alpha",
                PageRequest.of(0, 1, Sort.by(Sort.Order.desc("id"))));
        assertThat(dispatchPage.getTotalElements()).isEqualTo(1);
        assertThat(dispatchPage.getContent()).hasSize(1).extracting(Dispatch::getId).containsExactly(firstDispatch.getId());
        assertThat(dispatchPage.getContent()).noneMatch(value -> value.getId().equals(secondDispatch.getId()));
    }

    @Test
    void userPageJoinsOrganizationMembershipScopeInMongo() {
        Organization visibleOrg = saveOrganization();
        Organization hiddenOrg = saveOrganization();
        User visible = users.save(new User("visible-" + UUID.randomUUID() + "@example.test", "hash",
                "Scoped Mongo Person", null, User.Status.ACTIVE, java.util.Set.of(Role.DONOR)));
        User hidden = users.save(new User("hidden-" + UUID.randomUUID() + "@example.test", "hash",
                "Scoped Mongo Person", null, User.Status.ACTIVE, java.util.Set.of(Role.DONOR)));
        memberships.save(new OrganizationMembership(visible, visibleOrg, Role.MEDICAL_STAFF));
        memberships.save(new OrganizationMembership(hidden, hiddenOrg, Role.MEDICAL_STAFF));

        Page<User> page = users.findByMembershipOrganizations(List.of(visibleOrg.getId()), "scoped mongo",
                PageRequest.of(0, 1, Sort.by(Sort.Order.asc("id"))));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(User::getId).containsExactly(visible.getId());
        assertThat(page.getContent()).noneMatch(value -> value.getId().equals(hidden.getId()));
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

    private EmergencyRequest approvedRequest(Organization organization, Instant requiredBy, String patientRef) {
        String requestNumber = "MONGO-LIST-" + UUID.randomUUID();
        EmergencyRequest request = new EmergencyRequest(requestNumber, organization, patientRef,
                BloodGroup.O_POSITIVE, ComponentType.WHOLE_BLOOD, 1, EmergencyRequest.Priority.CRITICAL,
                requiredBy, "Mongo request list search", 1L);
        request.verify(2L);
        request.approve(2L);
        return requests.save(request);
    }

    private BloodUnit availableUnit(Organization organization, String unitNumber) {
        Instant collectedAt = Instant.now().minusSeconds(60);
        BloodUnit unit = new BloodUnit(unitNumber, BloodGroup.O_POSITIVE, ComponentType.WHOLE_BLOOD,
                collectedAt, collectedAt.plusSeconds(86400), "RACK-1", organization, null);
        unit.release(Instant.now());
        return unit;
    }
}
