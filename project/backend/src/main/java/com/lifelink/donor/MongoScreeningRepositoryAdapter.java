package com.lifelink.donor;

import com.lifelink.identity.UserRepository;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Instant;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoScreeningRepositoryAdapter implements ScreeningRepository {
    private final MongoScreeningRecordDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final DonationRepository donations;
    private final UserRepository users;
    private final MongoSequenceGenerator sequenceGenerator;

    public MongoScreeningRepositoryAdapter(MongoScreeningRecordDataRepository repository,
            MongoTemplate mongoTemplate, DonationRepository donations, UserRepository users,
            MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.donations = donations;
        this.users = users;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override public ScreeningRecord save(ScreeningRecord screening) {
        boolean isNew = screening.getId() == null;
        if (isNew) screening.assignMongoGeneratedId(sequenceGenerator.next(ScreeningRecord.class.getName()));
        screening.prepareMongoPersistence(Instant.now());
        ScreeningRecordDocument saved = repository.save(ScreeningRecordDocument.fromDomain(screening, isNew));
        saved.updateMetadataFrom(screening);
        return screening;
    }

    @Override public List<ScreeningRecord> findByDonationId(Long donationId) {
        return find(donationId, false);
    }

    @Override public List<ScreeningRecord> findByDonationIdOrderByCreatedAtDesc(Long donationId) {
        return find(donationId, true);
    }

    private List<ScreeningRecord> find(Long donationId, boolean sort) {
        Query query = Query.query(Criteria.where("donationId").is(donationId));
        if (sort) query.with(Sort.by(Sort.Direction.DESC, "createdAt"));
        return mongoTemplate.find(query, ScreeningRecordDocument.class).stream().map(this::toDomain).toList();
    }

    private ScreeningRecord toDomain(ScreeningRecordDocument document) {
        Donation donation = donations.findById(document.donationIdForMapping())
                .orElseThrow(() -> new IllegalStateException("Screening references a missing donation"));
        var user = users.findById(document.screenedByIdForMapping())
                .orElseThrow(() -> new IllegalStateException("Screening references a missing user"));
        return document.toDomain(donation, user);
    }
}
