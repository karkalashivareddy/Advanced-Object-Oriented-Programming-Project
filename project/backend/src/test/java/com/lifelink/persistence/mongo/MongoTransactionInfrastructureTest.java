package com.lifelink.persistence.mongo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lifelink.common.BaseEntity;
import com.lifelink.identity.Role;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.identity.OrganizationMembership;
import com.lifelink.identity.OrganizationMembershipRepository;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataMongoTest
@Import({MongoPersistenceConfiguration.class, MongoBaseEntityCallback.class,
        MongoSequenceGenerator.class, com.lifelink.identity.MongoUserRepositoryAdapter.class,
        com.lifelink.identity.MongoOrganizationMembershipRepositoryAdapter.class,
        com.lifelink.organization.MongoOrganizationRepositoryAdapter.class})
@ActiveProfiles("mongodb")
@TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers
class MongoTransactionInfrastructureTest {

    private static final String COLLECTION = "mongo_transaction_probes";

    @Container
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:7.0.50");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    @Qualifier("mongoTransactionManager")
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MongoSequenceGenerator sequenceGenerator;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @BeforeEach
    void prepareCollection() {
        if (!mongoTemplate.collectionExists(COLLECTION)) {
            mongoTemplate.createCollection(COLLECTION);
        }
        mongoTemplate.dropCollection(COLLECTION);
        mongoTemplate.createCollection(COLLECTION);
    }

    @Test
    void commitsWritesTogetherOnReplicaSet() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            mongoTemplate.insert(new TransactionProbe("first", "committed"), COLLECTION);
            mongoTemplate.insert(new TransactionProbe("second", "committed"), COLLECTION);
        });

        assertThat(mongoTemplate.count(
                org.springframework.data.mongodb.core.query.Query.query(
                        org.springframework.data.mongodb.core.query.Criteria.where("state").is("committed")),
                COLLECTION)).isEqualTo(2);
    }

    @Test
    void rollsBackAllWritesWhenTransactionFails() {
        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            mongoTemplate.insert(new TransactionProbe("first", "rolled-back"), COLLECTION);
            mongoTemplate.insert(new TransactionProbe("second", "rolled-back"), COLLECTION);
            throw new IllegalStateException("force transaction rollback");
        })).isInstanceOf(IllegalStateException.class)
                .hasMessage("force transaction rollback");

        assertThat(mongoTemplate.count(
                org.springframework.data.mongodb.core.query.Query.query(
                        org.springframework.data.mongodb.core.query.Criteria.where("state").is("rolled-back")),
                COLLECTION)).isZero();
    }

    @Test
    void assignsStableLongIdsAndTimestampsToDomainDocuments() {
        DomainProbe first = mongoTemplate.insert(new DomainProbe());
        DomainProbe second = mongoTemplate.insert(new DomainProbe());

        assertThat(first.getId()).isPositive();
        assertThat(second.getId()).isGreaterThan(first.getId());
        assertThat(first.getPublicId()).isNotBlank();
        assertThat(first.getCreatedAt()).isNotNull();
        assertThat(first.getUpdatedAt()).isNotNull();
    }

    @Test
    void allocatesDistinctSequenceValuesForConcurrentFirstUse() throws Exception {
        String sequenceName = "ConcurrentProbe-" + UUID.randomUUID();
        ExecutorService executor = Executors.newFixedThreadPool(10);
        try {
            List<Future<Long>> allocated = new ArrayList<>();
            for (int attempt = 0; attempt < 50; attempt++) {
                allocated.add(executor.submit(() -> sequenceGenerator.next(sequenceName)));
            }
            Set<Long> identifiers = new HashSet<>();
            for (Future<Long> identifier : allocated) {
                identifiers.add(identifier.get());
            }
            assertThat(identifiers).hasSize(50);
            assertThat(identifiers).contains(1L, 50L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentTransactionsCanAllocateIdsWithoutContendingOnTheSequenceDocument() throws Exception {
        String sequenceName = "TransactionalProbe-" + UUID.randomUUID();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<Long>> allocated = new ArrayList<>();
            for (int attempt = 0; attempt < 8; attempt++) {
                allocated.add(executor.submit(() -> {
                    start.await();
                    return new TransactionTemplate(transactionManager).execute(status -> {
                        long id = sequenceGenerator.next(sequenceName);
                        mongoTemplate.insert(new TransactionProbe("sequence-" + id, "concurrent"), COLLECTION);
                        return id;
                    });
                }));
            }
            start.countDown();
            Set<Long> identifiers = new HashSet<>();
            for (Future<Long> future : allocated) {
                identifiers.add(future.get());
            }
            assertThat(identifiers).hasSize(8);
            assertThat(mongoTemplate.count(
                    org.springframework.data.mongodb.core.query.Query.query(
                            org.springframework.data.mongodb.core.query.Criteria.where("state").is("concurrent")),
                    COLLECTION)).isEqualTo(8);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void persistsUsersThroughTheMongoProfileRepositoryAndEnforcesUniqueEmail() {
        String email = "mongo-" + UUID.randomUUID() + "@example.test";
        User user = userRepository.save(new User(email, "encoded-password", "Mongo Test User",
                null, User.Status.ACTIVE, Set.of(Role.DONOR)));

        assertThat(user.getId()).isPositive();
        assertThat(userRepository.findById(user.getId()).map(User::getEmail)).contains(email);
        assertThat(userRepository.findByEmail(email.toUpperCase())).isPresent();
        assertThat(userRepository.existsByEmail(email.toUpperCase())).isTrue();

        assertThatThrownBy(() -> userRepository.save(new User(email, "another-hash", "Duplicate",
                null, User.Status.ACTIVE, Set.of(Role.DONOR))))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void persistsOrganizationsThroughMongoWithVersionedUpdatesAndUniqueCodes() {
        String registrationCode = "m-" + UUID.randomUUID();
        Organization organization = organizationRepository.save(new Organization(
                "Mongo Test Hospital", Organization.Type.HOSPITAL, registrationCode,
                "Test City", "Test State", "hospital@example.test", null, "Test region"));
        Long id = organization.getId();

        Organization loaded = organizationRepository.findById(id).orElseThrow();
        loaded.verify();
        organizationRepository.save(loaded);

        assertThat(organizationRepository.findById(id).orElseThrow().isVerified()).isTrue();
        assertThat(organizationRepository.findByRegistrationCode(loaded.getRegistrationCode())).isPresent();
        assertThatThrownBy(() -> organizationRepository.save(new Organization(
                "Duplicate Hospital", Organization.Type.HOSPITAL, registrationCode,
                "Other City", "Other State", "duplicate@example.test", null, "Other region")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void persistsMembershipReferencesAndEnforcesOneMembershipPerOrganization() {
        User user = userRepository.save(new User("member-" + UUID.randomUUID() + "@example.test",
                "encoded-password", "Mongo Member", null, User.Status.ACTIVE, Set.of(Role.DONOR)));
        Organization organization = organizationRepository.save(new Organization(
                "Membership Hospital", Organization.Type.HOSPITAL, "m-" + UUID.randomUUID(),
                "City", "State", "membership@example.test", null, "Region"));
        OrganizationMembership membership = membershipRepository.save(
                new OrganizationMembership(user, organization, Role.HOSPITAL_ADMIN));

        assertThat(membershipRepository.existsByUserIdAndOrganizationId(
                user.getId(), organization.getId())).isTrue();
        assertThat(membershipRepository.findByUserId(user.getId()))
                .singleElement().extracting(OrganizationMembership::getRole)
                .isEqualTo(Role.HOSPITAL_ADMIN);
        assertThat(membershipRepository.findByOrganizationId(organization.getId()))
                .singleElement().extracting(item -> item.getUser().getEmail())
                .isEqualTo(user.getEmail());
        assertThatThrownBy(() -> membershipRepository.save(
                new OrganizationMembership(user, organization, Role.BLOOD_BANK_ADMIN)))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Document(COLLECTION)
    static class TransactionProbe {
        @Id
        private String id;
        private String state;

        protected TransactionProbe() {
        }

        TransactionProbe(String id, String state) {
            this.id = id;
            this.state = state;
        }
    }

    @Document("mongo_domain_probes")
    static class DomainProbe extends BaseEntity {
        protected DomainProbe() {
        }
    }
}
