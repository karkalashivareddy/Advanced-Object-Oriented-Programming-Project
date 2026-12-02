package com.lifelink.notification;

import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaNotificationRepositoryAdapter implements NotificationRepository {
    private final JpaNotificationDataRepository repository;

    public JpaNotificationRepositoryAdapter(JpaNotificationDataRepository repository) {
        this.repository = repository;
    }

    @Override public Notification save(Notification notification) { return repository.save(notification); }
    @Override public Optional<Notification> findById(Long id) { return repository.findById(id); }
    @Override public Optional<Notification> findByPublicId(String publicId) {
        return repository.findByPublicId(publicId);
    }
    @Override public long countByUserIdAndReadAtIsNull(Long userId) {
        return repository.countByUserIdAndReadAtIsNull(userId);
    }
    @Override public Page<Notification> findAllByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable) {
        return repository.findAllByUserIdOrderByCreatedAtDesc(userId, pageable);
    }
    @Override public void deleteAll() { repository.deleteAll(); }
}
