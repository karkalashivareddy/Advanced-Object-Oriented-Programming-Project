package com.lifelink.notification;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoNotificationDataRepository extends MongoRepository<NotificationDocument, Long> {
    Optional<NotificationDocument> findByPublicId(String publicId);
    long countByUserIdAndReadAtIsNull(Long userId);
    Page<NotificationDocument> findAllByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
