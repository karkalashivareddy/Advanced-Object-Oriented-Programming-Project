package com.lifelink.identity;

import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaRefreshTokenRepositoryAdapter implements RefreshTokenRepository {
    private final JpaRefreshTokenDataRepository repository;

    public JpaRefreshTokenRepositoryAdapter(JpaRefreshTokenDataRepository repository) {
        this.repository = repository;
    }

    @Override public RefreshToken save(RefreshToken token) { return repository.save(token); }
    @Override public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash);
    }
    @Override public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
        return repository.findByTokenHashForUpdate(tokenHash);
    }
    @Override public List<RefreshToken> findByUserId(Long userId) {
        return repository.findByUserId(userId);
    }
}
