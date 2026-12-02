package com.lifelink.identity;

import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoRefreshTokenRepositoryAdapter implements RefreshTokenRepository {
    private final MongoRefreshTokenDataRepository repository;
    private final UserRepository userRepository;
    private final MongoSequenceGenerator sequenceGenerator;

    public MongoRefreshTokenRepositoryAdapter(MongoRefreshTokenDataRepository repository,
                                              UserRepository userRepository,
                                              MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override
    public RefreshToken save(RefreshToken token) {
        if (token.getId() == null) {
            token.assignMongoGeneratedId(sequenceGenerator.next(RefreshToken.class.getName()));
        }
        repository.save(RefreshTokenDocument.fromDomain(token));
        return token;
    }

    @Override public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(this::toDomain);
    }

    @Override public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
        return findByTokenHash(tokenHash);
    }

    @Override public List<RefreshToken> findByUserId(Long userId) {
        return repository.findByUserId(userId).stream().map(this::toDomain).toList();
    }

    private RefreshToken toDomain(RefreshTokenDocument document) {
        User user = userRepository.findById(document.getUserId())
                .orElseThrow(() -> new IllegalStateException("Refresh token references a missing user"));
        return document.toDomain(user);
    }
}
