package com.lifelink.notification;

import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoNotificationRepositoryAdapter implements NotificationRepository {
    private final MongoNotificationDataRepository repository;
    private final UserRepository users;
    private final MongoSequenceGenerator sequences;

    public MongoNotificationRepositoryAdapter(MongoNotificationDataRepository repository,
                                               UserRepository users,
                                               MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.users = users;
        this.sequences = sequences;
    }

    @Override public Notification save(Notification notification) {
        boolean isNew = notification.getId() == null;
        if (isNew) {
            notification.assignMongoGeneratedId(sequences.next(Notification.class.getSimpleName()));
        }
        notification.prepareMongoPersistence(Instant.now());
        NotificationDocument saved = repository.save(NotificationDocument.fromDomain(notification, isNew));
        notification.restoreMongoState(notification.getId(), notification.getPublicId(),
                notification.getCreatedAt(), notification.getUpdatedAt(),
                saved.getVersion() == null ? 0 : saved.getVersion(),
                notification.getStatus(), notification.getReadAt());
        return saved.toDomain(notification.getUser());
    }

    @Override public Optional<Notification> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }
    @Override public Optional<Notification> findByPublicId(String publicId) {
        return repository.findByPublicId(publicId).map(this::toDomain);
    }
    @Override public long countByUserIdAndReadAtIsNull(Long userId) {
        return repository.countByUserIdAndReadAtIsNull(userId);
    }
    @Override public Page<Notification> findAllByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable) {
        return repository.findAllByUserIdOrderByCreatedAtDesc(userId, pageable).map(this::toDomain);
    }
    @Override public void deleteAll() { repository.deleteAll(); }

    private Notification toDomain(NotificationDocument document) {
        User user = users.findById(document.getUserId())
                .orElseThrow(() -> new IllegalStateException("Notification references a missing user"));
        return document.toDomain(user);
    }
}
