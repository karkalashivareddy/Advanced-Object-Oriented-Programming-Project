package com.lifelink.notification;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface NotificationRepository {
    Notification save(Notification notification);
    Optional<Notification> findById(Long id);
    Optional<Notification> findByPublicId(String publicId);
    long countByUserIdAndReadAtIsNull(Long userId);
    Page<Notification> findAllByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    void deleteAll();
}
