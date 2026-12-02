package com.lifelink.identity;

import java.util.Optional;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoUserRepositoryAdapter implements UserRepository {
    private final MongoUserDataRepository repository;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator;

    public MongoUserRepositoryAdapter(MongoUserDataRepository repository,
                                      com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override
    public Optional<User> findById(Long id) {
        return repository.findById(id).map(UserDocument::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email.trim().toLowerCase()).map(UserDocument::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email.trim().toLowerCase());
    }

    @Override
    public User save(User user) {
        boolean isNew = user.getId() == null;
        if (isNew) {
            user.assignMongoGeneratedId(sequenceGenerator.next(User.class.getName()));
        }
        user.prepareMongoPersistence(Instant.now());
        UserDocument saved = repository.save(UserDocument.fromDomain(user, isNew));
        saved.updateMetadataFrom(user);
        return user;
    }

    @Override
    public Page<User> findAll(Pageable pageable) {
        return repository.findAll(pageable).map(UserDocument::toDomain);
    }

    @Override
    public Page<User> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String email, String fullName, Pageable pageable) {
        return repository.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                email, fullName, pageable).map(UserDocument::toDomain);
    }
}
