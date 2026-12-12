package com.lifelink.emergency;

import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoEmergencyRequestRepositoryAdapter implements EmergencyRequestRepository {
    private final MongoEmergencyRequestDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final OrganizationRepository organizations;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    public MongoEmergencyRequestRepositoryAdapter(MongoEmergencyRequestDataRepository repository, MongoTemplate mongoTemplate,
            OrganizationRepository organizations, com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.organizations = organizations;
        this.sequences = sequences;
    }
    @Override public Optional<EmergencyRequest> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }
    @Override public Optional<EmergencyRequest> findByIdForUpdate(Long id) { return findById(id); }
    @Override public List<EmergencyRequest> findAll() { return repository.findAll().stream().map(this::toDomain).toList(); }
    @Override public Page<EmergencyRequest> findPageByOrganizations(Collection<Long> organizationIds,
            EmergencyRequest.Status status, EmergencyRequest.Priority priority, String search, Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return findPage(organizationIds, status, priority, search, pageable);
    }
    @Override public Page<EmergencyRequest> findPageUnscoped(EmergencyRequest.Status status,
            EmergencyRequest.Priority priority, String search, Pageable pageable) {
        return findPage(null, status, priority, search, pageable);
    }
    @Override public EmergencyRequest save(EmergencyRequest request) {
        boolean isNew = request.getId() == null;
        if (isNew) request.assignMongoGeneratedId(sequences.next(EmergencyRequest.class.getName()));
        request.prepareMongoPersistence(Instant.now());
        EmergencyRequestDocument saved = repository.save(EmergencyRequestDocument.fromDomain(request, isNew));
        saved.updateMetadataFrom(request);
        return request;
    }
    @Override public long countByStatus(EmergencyRequest.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("status").is(status)), EmergencyRequestDocument.class);
    }
    @Override public long countByRequestingOrganizationIdAndStatus(Long organizationId, EmergencyRequest.Status status) {
        return mongoTemplate.count(Query.query(Criteria.where("requestingOrganizationId").is(organizationId)
                .and("status").is(status)), EmergencyRequestDocument.class);
    }
    @Override public List<Long> findExpirableIds(Instant now, Collection<EmergencyRequest.Status> statuses) {
        Query query = Query.query(Criteria.where("requiredBy").lte(now).and("status").in(statuses));
        query.fields().include("_id");
        return mongoTemplate.find(query, EmergencyRequestDocument.class).stream()
                .map(EmergencyRequestDocument::getId).toList();
    }

    private Page<EmergencyRequest> findPage(Collection<Long> organizationIds,
            EmergencyRequest.Status status, EmergencyRequest.Priority priority, String search, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        if (organizationIds != null) filters.add(Criteria.where("requestingOrganizationId").in(organizationIds));
        if (status != null) filters.add(Criteria.where("status").is(status));
        if (priority != null) filters.add(Criteria.where("priority").is(priority));
        if (search != null && !search.isBlank()) {
            Pattern literal = Pattern.compile(Pattern.quote(search), Pattern.CASE_INSENSITIVE);
            filters.add(new Criteria().orOperator(
                    Criteria.where("requestNumber").regex(literal),
                    Criteria.where("publicId").regex(literal),
                    Criteria.where("patientRef").regex(literal),
                    Criteria.where("reason").regex(literal)));
        }
        Criteria criteria = filters.isEmpty() ? null : filters.size() == 1
                ? filters.getFirst() : new Criteria().andOperator(filters.toArray(Criteria[]::new));
        Query query = (criteria == null ? new Query() : Query.query(criteria)).with(pageable);
        Query countQuery = criteria == null ? new Query() : Query.query(criteria);
        List<EmergencyRequest> content = mongoTemplate.find(query, EmergencyRequestDocument.class)
                .stream().map(this::toDomain).toList();
        long total = mongoTemplate.count(countQuery, EmergencyRequestDocument.class);
        return new PageImpl<>(content, pageable, total);
    }
    private EmergencyRequest toDomain(EmergencyRequestDocument document) {
        Organization organization = organizations.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Emergency request references a missing organization"));
        return document.toDomain(organization);
    }
}
