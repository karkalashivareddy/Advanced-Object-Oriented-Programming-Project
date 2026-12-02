package com.lifelink.identity;

import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoOrganizationMembershipRepositoryAdapter implements OrganizationMembershipRepository {
    private final MongoOrganizationMembershipDataRepository repository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator;

    public MongoOrganizationMembershipRepositoryAdapter(
            MongoOrganizationMembershipDataRepository repository,
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override
    public OrganizationMembership save(OrganizationMembership membership) {
        boolean isNew = membership.getId() == null;
        if (isNew) membership.assignMongoGeneratedId(
                sequenceGenerator.next(OrganizationMembership.class.getName()));
        membership.prepareMongoPersistence(Instant.now());
        OrganizationMembershipDocument saved = repository.save(
                OrganizationMembershipDocument.fromDomain(membership, isNew));
        saved.updateMetadataFrom(membership);
        return membership;
    }

    @Override public List<OrganizationMembership> findByUserId(Long userId) {
        return repository.findByUserId(userId).stream().map(this::toDomain).toList();
    }
    @Override public List<OrganizationMembership> findByOrganizationId(Long organizationId) {
        return repository.findByOrganizationId(organizationId).stream().map(this::toDomain).toList();
    }
    @Override public boolean existsByUserIdAndOrganizationId(Long userId, Long organizationId) {
        return repository.existsByUserIdAndOrganizationId(userId, organizationId);
    }

    private OrganizationMembership toDomain(OrganizationMembershipDocument document) {
        User user = userRepository.findById(document.getUserId())
                .orElseThrow(() -> new IllegalStateException("Membership references a missing user"));
        Organization organization = organizationRepository.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Membership references a missing organization"));
        return document.toDomain(user, organization);
    }
}
