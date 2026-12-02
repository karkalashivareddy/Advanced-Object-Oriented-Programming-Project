package com.lifelink.identity;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoUserDataRepository extends MongoRepository<UserDocument, Long> {
    Optional<UserDocument> findByEmail(String email);
    boolean existsByEmail(String email);
    Page<UserDocument> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String email, String fullName, Pageable pageable);
}
