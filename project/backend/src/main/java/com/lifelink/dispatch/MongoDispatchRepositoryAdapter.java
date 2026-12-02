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
