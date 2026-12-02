package com.lifelink.donor;

import com.lifelink.persistence.mongo.MongoSequenceGenerator;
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
public class MongoConsentRepositoryAdapter implements ConsentRepository {
    private final MongoConsentRecordDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final DonorProfileRepository donors;
    private final MongoSequenceGenerator sequenceGenerator;

    public MongoConsentRepositoryAdapter(MongoConsentRecordDataRepository repository, MongoTemplate mongoTemplate,
            DonorProfileRepository donors, MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.donors = donors;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override public ConsentRecord save(ConsentRecord consent) {
        boolean isNew = consent.getId() == null;
        if (isNew) consent.assignMongoGeneratedId(sequenceGenerator.next(ConsentRecord.class.getName()));
        consent.prepareMongoPersistence(Instant.now());
        ConsentRecordDocument saved = repository.save(ConsentRecordDocument.fromDomain(consent, isNew));
        saved.updateMetadataFrom(consent);
        return consent;
    }

    @Override public Optional<ConsentRecord> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override public List<ConsentRecord> findByDonorId(Long donorId) {
        return find(new Criteria().andOperator(Criteria.where("donorId").is(donorId)));
    }

    @Override public List<ConsentRecord> findByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(
            Long donorId, String type) {
        return find(new Criteria().andOperator(Criteria.where("donorId").is(donorId),
                Criteria.where("type").is(type), Criteria.where("granted").is(true),
                Criteria.where("withdrawnAt").is(null)));
    }

    @Override public boolean existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(Long donorId, String type) {
        return mongoTemplate.exists(Query.query(new Criteria().andOperator(
                Criteria.where("donorId").is(donorId), Criteria.where("type").is(type),
                Criteria.where("granted").is(true), Criteria.where("withdrawnAt").is(null))),
                ConsentRecordDocument.class);
    }

    private List<ConsentRecord> find(Criteria criteria) {
        return mongoTemplate.find(Query.query(criteria), ConsentRecordDocument.class).stream().map(this::toDomain)
                .toList();
    }

    private ConsentRecord toDomain(ConsentRecordDocument document) {
        DonorProfile donor = donors.findById(document.donorIdForMapping())
                .orElseThrow(() -> new IllegalStateException("Consent references a missing donor profile"));
        return document.toDomain(donor);
    }
}
