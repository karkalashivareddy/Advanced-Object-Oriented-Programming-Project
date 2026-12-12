package com.lifelink.dispatch;

import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import com.lifelink.reservation.Reservation;
import com.lifelink.reservation.ReservationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.ArrayList;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoDispatchRepositoryAdapter implements DispatchRepository {
    private final MongoDispatchDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final ReservationRepository reservations;
    private final EmergencyRequestRepository requests;
    private final OrganizationRepository organizations;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    public MongoDispatchRepositoryAdapter(MongoDispatchDataRepository repository, MongoTemplate mongoTemplate,
            ReservationRepository reservations, EmergencyRequestRepository requests,
            OrganizationRepository organizations, com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.reservations = reservations;
        this.requests = requests;
        this.organizations = organizations;
        this.sequences = sequences;
    }
    @Override public Optional<Dispatch> findById(Long id) { return repository.findById(id).map(this::toDomain); }
    @Override public List<Dispatch> findAll() { return repository.findAll().stream().map(this::toDomain).toList(); }
    @Override public Page<Dispatch> findPageByOrganizations(Collection<Long> organizationIds, Dispatch.Status status,
            Long organizationId, Long reservationId, Long requestId, String search, Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return findPage(organizationIds, status, organizationId, reservationId, requestId, search, pageable);
    }
    @Override public Page<Dispatch> findPageUnscoped(Dispatch.Status status, Long organizationId,
            Long reservationId, Long requestId, String search, Pageable pageable) {
        return findPage(null, status, organizationId, reservationId, requestId, search, pageable);
    }
    private Page<Dispatch> findPage(Collection<Long> organizationIds, Dispatch.Status status, Long organizationId,
            Long reservationId, Long requestId, String search, Pageable pageable) {
        Query query = pageQuery(organizationIds, status, organizationId, reservationId, requestId, search);
        long total = mongoTemplate.count(query, DispatchDocument.class);
        List<Dispatch> content = mongoTemplate.find(query.with(pageable), DispatchDocument.class).stream()
                .map(this::toDomain).toList();
        return new PageImpl<>(content, pageable, total);
    }
    private Query pageQuery(Collection<Long> organizationIds, Dispatch.Status status, Long organizationId,
            Long reservationId, Long requestId, String search) {
        List<Criteria> filters = new ArrayList<>();
        if (organizationIds != null) filters.add(Criteria.where("organizationId").in(organizationIds));
        if (status != null) filters.add(Criteria.where("status").is(status));
        if (organizationId != null) filters.add(Criteria.where("organizationId").is(organizationId));
        if (reservationId != null) filters.add(Criteria.where("reservationId").is(reservationId));
        if (requestId != null) filters.add(Criteria.where("requestId").is(requestId));
        if (search != null && !search.isBlank()) {
            String literal = Pattern.quote(search.trim());
            List<Criteria> terms = new ArrayList<>();
            terms.add(Criteria.where("publicId").regex(literal, "i"));
            terms.add(Criteria.where("assignedStaff").regex(literal, "i"));
            try {
                Long numeric = Long.valueOf(search.trim());
                terms.add(Criteria.where("_id").is(numeric));
                terms.add(Criteria.where("reservationId").is(numeric));
                terms.add(Criteria.where("requestId").is(numeric));
            } catch (NumberFormatException ignored) { }
            filters.add(new Criteria().orOperator(terms.toArray(Criteria[]::new)));
        }
        return filters.isEmpty() ? new Query() : new Query(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
    }
    @Override public long count() { return repository.count(); }
    @Override public Dispatch save(Dispatch dispatch) {
        boolean isNew = dispatch.getId() == null;
        if (isNew) dispatch.assignMongoGeneratedId(sequences.next(Dispatch.class.getName()));
        dispatch.prepareMongoPersistence(Instant.now());
        DispatchDocument saved = repository.save(DispatchDocument.fromDomain(dispatch, isNew));
        saved.updateMetadataFrom(dispatch);
        return dispatch;
    }
    @Override public Optional<Dispatch> findByIdempotencyKey(String key) {
        return repository.findByIdempotencyKey(key).map(this::toDomain);
    }
    @Override public boolean existsByReservationId(Long id) { return repository.existsByReservationId(id); }
    @Override public List<Dispatch> findByRequestId(Long id) {
        return repository.findByRequestId(id).stream().map(this::toDomain).toList();
    }
    @Override public long countByStatus(Dispatch.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("status").is(status)), DispatchDocument.class);
    }
    @Override public long countByOrganizationIdAndStatus(Long id, Dispatch.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("organizationId").is(id).and("status").is(status)),
                DispatchDocument.class);
    }
    private Dispatch toDomain(DispatchDocument document) {
        Reservation reservation = reservations.findById(document.getReservationId())
                .orElseThrow(() -> new IllegalStateException("Dispatch references a missing reservation"));
        EmergencyRequest request = requests.findById(document.getRequestId())
                .orElseThrow(() -> new IllegalStateException("Dispatch references a missing request"));
        Organization organization = organizations.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Dispatch references a missing organization"));
        return document.toDomain(reservation, request, organization);
    }
}
