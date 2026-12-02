package com.lifelink.donor;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.GeoPoint;
import com.lifelink.identity.MongoUserRepositoryAdapter;
import com.lifelink.identity.Role;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.organization.MongoOrganizationRepositoryAdapter;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import com.lifelink.persistence.mongo.MongoBaseEntityCallback;
import com.lifelink.persistence.mongo.MongoPersistenceConfiguration;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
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
@Import({MongoPersistenceConfiguration.class, MongoBaseEntityCallback.class, MongoSequenceGenerator.class,
        MongoUserRepositoryAdapter.class, MongoOrganizationRepositoryAdapter.class,
        MongoDonorProfileRepositoryAdapter.class, MongoConsentRepositoryAdapter.class,
        MongoDonationRepositoryAdapter.class, MongoScreeningRepositoryAdapter.class,
        MongoAppointmentRepositoryAdapter.class})
@ActiveProfiles("mongodb")
@TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers(disabledWithoutDocker = true)
class MongoDonorPersistenceTest {
    @Container
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.14");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired private UserRepository users;
    @Autowired private OrganizationRepository organizations;
    @Autowired private DonorProfileRepository donors;
    @Autowired private ConsentRepository consents;
    @Autowired private DonationRepository donations;
    @Autowired private ScreeningRepository screenings;
    @Autowired private AppointmentRepository appointments;
    @Autowired private MongoTemplate mongoTemplate;

    @Test
    void persistsDonorVerticalReferencesQueriesAndGeoConsentSafely() {
        User user = createUser();
        Organization organization = createOrganization();
        DonorProfile donor = donors.save(new DonorProfile(user, BloodGroup.O_POSITIVE, LocalDate.of(1990, 1, 2),
                "private address", "Pune", "Maharashtra", "IN_APP"));

        assertThat(donor.getId()).isPositive();
        assertThat(donors.findByUserId(user.getId())).get().satisfies(loaded -> {
            assertThat(loaded.getBloodGroup()).isEqualTo(BloodGroup.O_POSITIVE);
            assertThat(loaded.getUser().getId()).isEqualTo(user.getId());
            assertThat(loaded.getPublicId()).isEqualTo(donor.getPublicId());
        });
        assertThat(donors.searchOwned(user.getId(), BloodGroup.O_POSITIVE, DonorProfile.Availability.AVAILABLE,
                "pun", null, user.getFullName(), org.springframework.data.domain.PageRequest.of(0, 10)))
                .hasSize(1);
        assertThat(donors.findVisibleToUser(createUser().getId(), Set.of(organization.getId()), null, null,
                null, null, null, org.springframework.data.domain.PageRequest.of(0, 10))).hasSize(0);

        Instant locationTime = Instant.now();
        donor.updateLocation(new GeoPoint(18.5204, 73.8567), locationTime);
        donors.save(donor);
        ConsentRecord consent = consents.save(new ConsentRecord(donor, "LOCATION_DISCOVERY", true));
        assertThat(consents.existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(
                donor.getId(), "LOCATION_DISCOVERY")).isTrue();
        assertThat(consents.findByDonorId(donor.getId())).singleElement()
                .extracting(ConsentRecord::getGrantedAt).isNotNull();
        User nearbyWithoutConsentUser = createUser();
        DonorProfile nearbyWithoutConsent = donors.save(new DonorProfile(nearbyWithoutConsentUser,
                BloodGroup.O_POSITIVE, null, null, "Pune", "Maharashtra", "IN_APP"));
        nearbyWithoutConsent.updateLocation(new GeoPoint(18.5204, 73.8567), locationTime);
        donors.save(nearbyWithoutConsent);
        DonorProfile outsideRadius = donors.save(new DonorProfile(createUser(),
                BloodGroup.O_POSITIVE, null, null, "Pune", "Maharashtra", "IN_APP"));
        outsideRadius.updateLocation(new GeoPoint(18.6, 73.8567), locationTime);
        donors.save(outsideRadius);
        consents.save(new ConsentRecord(outsideRadius, "LOCATION_DISCOVERY", true));
        DonorProfile closest = donors.save(new DonorProfile(createUser(),
                BloodGroup.O_POSITIVE, null, null, "Pune", "Maharashtra", "IN_APP"));
        closest.updateLocation(new GeoPoint(18.521, 73.854), locationTime);
        donors.save(closest);
        ConsentRecord closestConsent = consents.save(new ConsentRecord(closest, "LOCATION_DISCOVERY", true));

        assertThat(donors.findNearbyOptedIn(BloodGroup.O_POSITIVE.name(),
                18.521, 73.854, 18.4, 18.7, 73.7, 74.0, 5, Instant.now().minusSeconds(30),
                org.springframework.data.domain.PageRequest.of(0, 10))).extracting(DonorProfile::getId)
                .containsExactly(closest.getId(), donor.getId());
        assertThat(donors.findNearbyOptedIn(BloodGroup.O_POSITIVE.name(),
                18.521, 73.854, 18.4, 18.7, 73.7, 74.0, 5, Instant.now().minusSeconds(30),
                org.springframework.data.domain.PageRequest.of(0, 1))).extracting(DonorProfile::getId)
                .containsExactly(closest.getId());
        Document storedLocation = mongoTemplate.getCollection("donor_profiles")
                .find(new Document("_id", donor.getId())).first();
        assertThat(storedLocation).containsKey("location").doesNotContainKeys("latitude", "longitude");
        assertThat(mongoTemplate.indexOps(DonorProfileDocument.class).getIndexInfo())
                .anySatisfy(index -> assertThat(index.getIndexFields().toString()).contains("location"));

        Donation donation = donations.save(new Donation(donor, organization, null, Instant.now(), "donation note"));
        Donation loadedDonation = donations.findById(donation.getId()).orElseThrow();
        assertThat(loadedDonation.getDonor().getId()).isEqualTo(donor.getId());
        assertThat(loadedDonation.getOrganization().getId()).isEqualTo(organization.getId());
        assertThat(donations.findByOrganizationIdOrderByDonatedAtDesc(organization.getId()))
                .extracting(Donation::getId).contains(donation.getId());
        assertThat(donations.existsByDonorIdAndOrganizationId(donor.getId(), organization.getId())).isTrue();

        loadedDonation.screen(true);
        donations.save(loadedDonation);
        ScreeningRecord screening = screenings.save(new ScreeningRecord(loadedDonation, true, "passed", user));
        assertThat(screenings.findByDonationIdOrderByCreatedAtDesc(donation.getId()))
                .singleElement().satisfies(loaded -> {
                    assertThat(loaded.getScreenedBy().getId()).isEqualTo(user.getId());
                    assertThat(loaded.getScreenedAt())
                            .isEqualTo(screening.getScreenedAt().truncatedTo(ChronoUnit.MILLIS));
                });

        consent.withdraw(Instant.now());
        consents.save(consent);
        donor.clearLocation();
        donors.save(donor);
        closestConsent.withdraw(Instant.now());
        consents.save(closestConsent);
        closest.clearLocation();
        donors.save(closest);
        assertThat(consents.existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(
                donor.getId(), "LOCATION_DISCOVERY")).isFalse();
        assertThat(donors.findNearbyOptedIn(BloodGroup.O_POSITIVE.name(),
                18.521, 73.854, 18.4, 18.7, 73.7, 74.0, 5, Instant.now().minusSeconds(30),
                org.springframework.data.domain.PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void persistsAppointmentTransitionsAndDonorOrganizationQueries() {
        User user = createUser();
        Organization organization = createOrganization();
        DonorProfile donor = donors.save(new DonorProfile(user, BloodGroup.O_POSITIVE,
                LocalDate.of(1990, 1, 2), null, "Pune", "Maharashtra", "IN_APP"));
        Appointment appointment = appointments.save(new Appointment(donor, organization,
                Instant.now().plus(2, ChronoUnit.DAYS), "synthetic appointment"));

        assertThat(appointment.getId()).isPositive();
        appointment = appointments.findById(appointment.getId()).orElseThrow();
        appointment.confirm();
        appointments.save(appointment);

        assertThat(appointments.findByDonorIdOrderByScheduledAtDesc(donor.getId()))
                .singleElement().satisfies(saved -> {
                    assertThat(saved.getStatus()).isEqualTo(Appointment.Status.CONFIRMED);
                    assertThat(saved.getOrganization().getId()).isEqualTo(organization.getId());
                });
        assertThat(appointments.findByOrganizationIdOrderByScheduledAtDesc(organization.getId()))
                .extracting(Appointment::getId).contains(appointment.getId());
        assertThat(appointments.existsByDonorIdAndOrganizationId(donor.getId(), organization.getId())).isTrue();
    }

    private User createUser() {
        return users.save(new User("donor-" + UUID.randomUUID() + "@example.test", "encoded",
                "Mongo Donor", null, User.Status.ACTIVE, Set.of(Role.DONOR)));
    }

    private Organization createOrganization() {
        return organizations.save(new Organization("Mongo Blood Bank", Organization.Type.BLOOD_BANK,
                "blood-" + UUID.randomUUID(), "Pune", "Maharashtra", "blood@example.test",
                null, "Pune region"));
    }
}
