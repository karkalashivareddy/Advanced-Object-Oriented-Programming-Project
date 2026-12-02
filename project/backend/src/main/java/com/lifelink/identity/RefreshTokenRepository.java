package com.lifelink.identity;

import java.util.List;
import java.util.Optional;

public interface RefreshTokenRepository {
    RefreshToken save(RefreshToken token);
    Optional<RefreshToken> findByTokenHash(String tokenHash);
    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);
    List<RefreshToken> findByUserId(Long userId);
}
