package com.lifelink.organization;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoOrganizationRepositoryAdapter implements OrganizationRepository {
    private final MongoOrganizationDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator;

    public MongoOrganizationRepositoryAdapter(MongoOrganizationDataRepository repository,
                                             MongoTemplate mongoTemplate,
                                             com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override public Optional<Organization> findById(Long id) {
        return repository.findById(id).map(OrganizationDocument::toDomain);
    }
    @Override public Organization save(Organization organization) {
        boolean isNew = organization.getId() == null;
        if (isNew) organization.assignMongoGeneratedId(
                sequenceGenerator.next(Organization.class.getName()));
        organization.prepareMongoPersistence(Instant.now());
        OrganizationDocument saved = repository.save(OrganizationDocument.fromDomain(organization, isNew));
        saved.updateMetadataFrom(organization);
        return organization;
    }
    @Override public Page<Organization> findAll(Pageable pageable) {
        return repository.findAll(pageable).map(OrganizationDocument::toDomain);
    }
    @Override public long count() { return repository.count(); }
    @Override public Optional<Organization> findByRegistrationCode(String code) {
        return repository.findByRegistrationCode(code.trim().toUpperCase()).map(OrganizationDocument::toDomain);
    }
    @Override public List<Organization> findByActiveTrue() {
        return repository.findByActiveTrue().stream().map(OrganizationDocument::toDomain).toList();
    }
    @Override public Page<Organization> findByIdInForPage(Collection<Long> ids, Pageable pageable) {
        return repository.findByIdInOrderByIdAsc(ids, pageable).map(OrganizationDocument::toDomain);
    }
    @Override public List<Long> findLowStockIds(Collection<Long> ids, int threshold) {
        if (ids.isEmpty()) return List.of();
        return lowStockPipeline(ids, threshold);
    }
    @Override public List<Long> findAllLowStockIds(int threshold) {
        return lowStockPipeline(null, threshold);
    }

    private List<Long> lowStockPipeline(Collection<Long> organizationIds, int threshold) {
        Document organizationMatch = organizationIds == null
                ? new Document()
                : new Document("_id", new Document("$in", organizationIds));
        List<Document> pipeline = List.of(
                new Document("$match", organizationMatch),
                new Document("$lookup", new Document("from", "blood_units")
                        .append("let", new Document("organizationId", "$_id"))
                        .append("pipeline", List.of(new Document("$match", new Document("$expr",
                                new Document("$and", List.of(
                                        new Document("$eq", List.of("$organizationId", "$$organizationId")),
                                        new Document("$eq", List.of("$status", "AVAILABLE"))))))))
                        .append("as", "availableUnits")),
                new Document("$addFields", new Document("availableCount",
                        new Document("$size", "$availableUnits"))),
                new Document("$match", new Document("availableCount", new Document("$lt", threshold))),
                new Document("$project", new Document("_id", 1)));
        return mongoTemplate.getCollection("organizations").aggregate(pipeline)
                .map(document -> document.getLong("_id"))
                .into(new java.util.ArrayList<>());
    }
}
