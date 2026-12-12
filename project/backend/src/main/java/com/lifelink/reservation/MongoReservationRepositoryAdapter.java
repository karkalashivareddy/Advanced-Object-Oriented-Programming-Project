package com.lifelink.reservation;

import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.inventory.BloodUnit;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoReservationRepositoryAdapter implements ReservationRepository {
    private static final List<Reservation.Status> EXPIRABLE =
            List.of(Reservation.Status.ACTIVE, Reservation.Status.CONFIRMED);
    private final MongoReservationDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final BloodUnitRepository units;
    private final EmergencyRequestRepository requests;
    private final OrganizationRepository organizations;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    public MongoReservationRepositoryAdapter(MongoReservationDataRepository repository, MongoTemplate mongoTemplate,
            BloodUnitRepository units, EmergencyRequestRepository requests, OrganizationRepository organizations,
            com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.units = units;
        this.requests = requests;
        this.organizations = organizations;
        this.sequences = sequences;
    }
    @Override public Optional<Reservation> findById(Long id) { return repository.findById(id).map(this::toDomain); }
    @Override public List<Reservation> findAll() { return repository.findAll().stream().map(this::toDomain).toList(); }
    @Override public Page<Reservation> findPageByOrganizations(Collection<Long> organizationIds,
            Reservation.Status status, Long organizationId, Long unitId, Long requestId, String search,
            Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return findPage(organizationIds, status, organizationId, unitId, requestId, search, pageable);
    }
    @Override public Page<Reservation> findPageUnscoped(Reservation.Status status, Long organizationId,
            Long unitId, Long requestId, String search, Pageable pageable) {
        return findPage(null, status, organizationId, unitId, requestId, search, pageable);
    }
    private Page<Reservation> findPage(Collection<Long> organizationIds, Reservation.Status status,
            Long organizationId, Long unitId, Long requestId, String search, Pageable pageable) {
        Query query = pageQuery(organizationIds, status, organizationId, unitId, requestId, search);
        long total = mongoTemplate.count(query, ReservationDocument.class);
        List<Reservation> content = mongoTemplate.find(query.with(pageable), ReservationDocument.class).stream()
                .map(this::toDomain).toList();
        return new PageImpl<>(content, pageable, total);
    }
    private Query pageQuery(Collection<Long> organizationIds, Reservation.Status status, Long organizationId,
            Long unitId, Long requestId, String search) {
        Criteria criteria = new Criteria();
        List<Criteria> filters = new java.util.ArrayList<>();
        if (organizationIds != null) filters.add(Criteria.where("organizationId").in(organizationIds));
        if (status != null) filters.add(Criteria.where("status").is(status));
        if (organizationId != null) filters.add(Criteria.where("organizationId").is(organizationId));
        if (unitId != null) filters.add(Criteria.where("bloodUnitId").is(unitId));
        if (requestId != null) filters.add(Criteria.where("requestId").is(requestId));
        if (search != null && !search.isBlank()) {
            String literal = Pattern.quote(search.trim());
            List<Criteria> searchTerms = new java.util.ArrayList<>();
            searchTerms.add(Criteria.where("publicId").regex(literal, "i"));
            try {
                Long numeric = Long.valueOf(search.trim());
                searchTerms.add(Criteria.where("_id").is(numeric));
                searchTerms.add(Criteria.where("bloodUnitId").is(numeric));
                searchTerms.add(Criteria.where("requestId").is(numeric));
            } catch (NumberFormatException ignored) { }
            filters.add(new Criteria().orOperator(searchTerms.toArray(Criteria[]::new)));
        }
        return filters.isEmpty() ? new Query() : new Query(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
    }
    @Override public Reservation save(Reservation reservation) {
        boolean isNew = reservation.getId() == null;
        if (isNew) reservation.assignMongoGeneratedId(sequences.next(Reservation.class.getName()));
        reservation.prepareMongoPersistence(Instant.now());
        ReservationDocument saved = repository.save(ReservationDocument.fromDomain(reservation, isNew));
        saved.updateMetadataFrom(reservation);
        return reservation;
    }
    @Override public Optional<Reservation> findByIdempotencyKey(String key) {
        return repository.findByIdempotencyKey(key).map(this::toDomain);
    }
    @Override public List<Reservation> findExpired(Instant now) {
        return repository.findByStatusInAndExpiresAtBefore(EXPIRABLE, now).stream().map(this::toDomain).toList();
    }
    @Override public List<Reservation> findByRequestId(Long id) {
        return repository.findByRequestId(id).stream().map(this::toDomain).toList();
    }
    @Override public long countByStatus(Reservation.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("status").is(status)), ReservationDocument.class);
    }
    @Override public long countByOrganizationIdAndStatus(Long id, Reservation.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("organizationId").is(id).and("status").is(status)),
                ReservationDocument.class);
    }
    @Override public void markActiveUnit(Long id) {
        Query query = Query.query(Criteria.where("_id").is(id).and("status").is(Reservation.Status.ACTIVE));
        ReservationDocument reservation = repository.findById(id).orElseThrow();
        mongoTemplate.updateFirst(query, new Update().set("activeUnitId", reservation.getBloodUnitId()).inc("version", 0),
                ReservationDocument.class);
    }
    @Override public void clearActiveUnit(Long id) {
        mongoTemplate.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().unset("activeUnitId").inc("version", 0), ReservationDocument.class);
    }
    @Override public void clearActiveUnit(Reservation reservation) {
        clearActiveUnit(reservation.getId());
        repository.findById(reservation.getId()).ifPresent(document -> document.updateMetadataFrom(reservation));
    }
    private Reservation toDomain(ReservationDocument document) {
        BloodUnit unit = units.findById(document.getBloodUnitId())
                .orElseThrow(() -> new IllegalStateException("Reservation references a missing blood unit"));
        EmergencyRequest request = requests.findById(document.getRequestId())
                .orElseThrow(() -> new IllegalStateException("Reservation references a missing request"));
        Organization organization = organizations.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Reservation references a missing organization"));
        return document.toDomain(unit, request, organization);
    }
}
