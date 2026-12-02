package com.lifelink.inventory;

import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
class MongoStorageLocationRepositoryAdapter implements StorageLocationRepository {
    private final MongoStorageLocationDataRepository repository;
    private final OrganizationRepository organizations;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    MongoStorageLocationRepositoryAdapter(MongoStorageLocationDataRepository repository,
            OrganizationRepository organizations, com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.organizations = organizations;
        this.sequences = sequences;
    }
    @Override public Optional<StorageLocation> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }
    @Override public StorageLocation save(StorageLocation location) {
        boolean isNew = location.getId() == null;
        if (isNew) location.assignMongoGeneratedId(sequences.next(StorageLocation.class.getName()));
        location.prepareMongoPersistence(Instant.now());
        StorageLocationDocument saved = repository.save(StorageLocationDocument.fromDomain(location, isNew));
        saved.updateMetadataFrom(location);
        return location;
    }
    @Override public List<StorageLocation> findByOrganizationId(Long organizationId) {
        return repository.findByOrganizationId(organizationId).stream().map(this::toDomain).toList();
    }
    private StorageLocation toDomain(StorageLocationDocument document) {
        Organization organization = organizations.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Storage location references a missing organization"));
        return document.toDomain(organization);
    }
}
