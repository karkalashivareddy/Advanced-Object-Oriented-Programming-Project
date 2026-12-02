package com.lifelink.inventory;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoBloodUnitRepositoryAdapter implements BloodUnitRepository {
    private final MongoBloodUnitDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final OrganizationRepository organizations;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    public MongoBloodUnitRepositoryAdapter(MongoBloodUnitDataRepository repository, MongoTemplate mongoTemplate,
            OrganizationRepository organizations, com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.organizations = organizations;
        this.sequences = sequences;
    }

    @Override public Optional<BloodUnit> findById(Long id) { return repository.findById(id).map(this::toDomain); }
    @Override public Optional<BloodUnit> findByIdForUpdate(Long id) { return findById(id); }
    @Override public List<BloodUnit> findAll() { return repository.findAll().stream().map(this::toDomain).toList(); }
    @Override public long count() { return repository.count(); }

    @Override public BloodUnit save(BloodUnit unit) {
        boolean isNew = unit.getId() == null;
        if (isNew) unit.assignMongoGeneratedId(sequences.next(BloodUnit.class.getName()));
        unit.prepareMongoPersistence(Instant.now());
        Long donationId = unit.getDonationId();
        if (donationId == null && !isNew) {
            donationId = repository.findById(unit.getId()).map(BloodUnitDocument::getDonationId).orElse(null);
        }
        BloodUnitDocument saved = repository.save(BloodUnitDocument.fromDomain(unit, donationId, isNew));
        saved.updateMetadataFrom(unit);
        return unit;
    }

    @Override public List<BloodUnit> findAvailableCandidatesForOrganizations(Collection<Long> ids,
            BloodGroup group, ComponentType component, Instant now) {
        if (ids.isEmpty()) return List.of();
        Query query = availableQuery(group, component, now).addCriteria(Criteria.where("organizationId").in(ids));
        return mongoTemplate.find(query.with(Sort.by(Sort.Order.asc("expiresAt"), Sort.Order.asc("_id"))),
                BloodUnitDocument.class).stream()
                .map(this::toDomain).toList();
    }
    @Override public List<BloodUnit> findAvailableCandidates(Long orgId, BloodGroup group,
            ComponentType component, Instant now) {
        Query query = availableQuery(group, component, now);
        if (orgId != null) query.addCriteria(Criteria.where("organizationId").is(orgId));
        return mongoTemplate.find(query.with(Sort.by(Sort.Order.asc("expiresAt"), Sort.Order.asc("_id"))),
                BloodUnitDocument.class).stream().map(this::toDomain).toList();
    }
    @Override public Page<BloodUnit> search(Long orgId, BloodGroup group, ComponentType component,
            BloodUnit.Status status, Integer days, Instant cutoff, Pageable pageable) {
        Query query = new Query();
        if (orgId != null) query.addCriteria(Criteria.where("organizationId").is(orgId));
        if (group != null) query.addCriteria(Criteria.where("bloodGroup").is(group));
        if (component != null) query.addCriteria(Criteria.where("componentType").is(component));
        if (status != null) query.addCriteria(Criteria.where("status").is(status));
        if (days != null) query.addCriteria(Criteria.where("expiresAt").lt(cutoff));
        long total = mongoTemplate.count(query, BloodUnitDocument.class);
        List<BloodUnit> values = mongoTemplate.find(query.with(pageable), BloodUnitDocument.class)
                .stream().map(this::toDomain).toList();
        return new PageImpl<>(values, pageable, total);
    }
    @Override public long countByOrganizationIdAndStatus(Long id, BloodUnit.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("organizationId").is(id).and("status").is(status)),
                BloodUnitDocument.class);
    }
    @Override public long countByStatus(BloodUnit.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("status").is(status)), BloodUnitDocument.class);
    }
    @Override public List<BloodUnit> findByDonationId(Long id) {
        return repository.findByDonationId(id).stream().map(this::toDomain).toList();
    }
    @Override public List<BloodUnit> findExpiring(Instant cutoff, List<BloodUnit.Status> statuses) {
        return expiringQuery(cutoff, statuses).stream().map(this::toDomain).toList();
    }
    @Override public List<BloodUnit> findExpiringBetween(Instant from, Instant cutoff,
            List<BloodUnit.Status> statuses) {
        Query query = Query.query(Criteria.where("expiresAt").gte(from).lt(cutoff).and("status").in(statuses))
                .with(Sort.by(Sort.Order.asc("expiresAt")));
        return mongoTemplate.find(query, BloodUnitDocument.class).stream().map(this::toDomain).toList();
    }
    @Override public boolean reserveIfAvailable(BloodUnit unit, Long reservationId, Instant now) {
        Query query = Query.query(Criteria.where("_id").is(unit.getId()).and("status").is(BloodUnit.Status.AVAILABLE)
                .and("released").is(true).and("expiresAt").gt(now).and("activeReservationId").is(null));
        BloodUnitDocument reserved = mongoTemplate.findAndModify(query,
                new Update().set("status", BloodUnit.Status.RESERVED).set("activeReservationId", reservationId),
                FindAndModifyOptions.options().returnNew(true), BloodUnitDocument.class);
        if (reserved == null) return false;
        unit.reserve(reservationId, now);
        reserved.updateMetadataFrom(unit);
        return true;
    }

    private Query availableQuery(BloodGroup group, ComponentType component, Instant now) {
        Query query = Query.query(Criteria.where("status").is(BloodUnit.Status.AVAILABLE)
                .and("released").is(true).and("expiresAt").gt(now).and("activeReservationId").is(null));
        if (group != null) query.addCriteria(Criteria.where("bloodGroup").is(group));
        if (component != null) query.addCriteria(Criteria.where("componentType").is(component));
        return query;
    }
    private List<BloodUnitDocument> expiringQuery(Instant cutoff, List<BloodUnit.Status> statuses) {
        return mongoTemplate.find(Query.query(Criteria.where("expiresAt").lt(cutoff).and("status").in(statuses))
                .with(Sort.by(Sort.Order.asc("expiresAt"))), BloodUnitDocument.class);
    }
    private BloodUnit toDomain(BloodUnitDocument document) {
        Organization organization = organizations.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Blood unit references a missing organization"));
        return document.toDomain(organization);
    }
}
