package com.lifelink.donor;

import com.lifelink.organization.OrganizationRepository;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoDonationRepositoryAdapter implements DonationRepository {
    private final MongoDonationDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final DonorProfileRepository donors;
    private final OrganizationRepository organizations;
    private final MongoSequenceGenerator sequenceGenerator;

    public MongoDonationRepositoryAdapter(MongoDonationDataRepository repository, MongoTemplate mongoTemplate,
            DonorProfileRepository donors, OrganizationRepository organizations,
            MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.donors = donors;
        this.organizations = organizations;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override public Donation save(Donation donation) {
        boolean isNew = donation.getId() == null;
        if (isNew) donation.assignMongoGeneratedId(sequenceGenerator.next(Donation.class.getName()));
        donation.prepareMongoPersistence(Instant.now());
        DonationDocument saved = repository.save(DonationDocument.fromDomain(donation, isNew));
        saved.updateMetadataFrom(donation);
        return donation;
    }

    @Override public Optional<Donation> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override public List<Donation> findByOrganizationIdOrderByDonatedAtDesc(Long organizationId) {
        return find(Criteria.where("organizationId").is(organizationId));
    }

    @Override public List<Donation> findByDonorIdOrderByDonatedAtDesc(Long donorId) {
        return find(Criteria.where("donorId").is(donorId));
    }

    @Override public boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId) {
        return mongoTemplate.exists(Query.query(new Criteria().andOperator(Criteria.where("donorId").is(donorId),
                Criteria.where("organizationId").is(organizationId))), DonationDocument.class);
    }

    private List<Donation> find(Criteria criteria) {
        return mongoTemplate.find(Query.query(criteria).with(Sort.by(Sort.Direction.DESC, "donatedAt")),
                DonationDocument.class).stream().map(this::toDomain).toList();
    }

    private Donation toDomain(DonationDocument document) {
        DonorProfile donor = donors.findById(document.donorIdForMapping())
                .orElseThrow(() -> new IllegalStateException("Donation references a missing donor profile"));
        var organization = organizations.findById(document.organizationIdForMapping())
                .orElseThrow(() -> new IllegalStateException("Donation references a missing organization"));
        return document.toDomain(donor, organization);
    }
}
