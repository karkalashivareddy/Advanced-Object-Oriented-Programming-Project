package com.lifelink.notification;

import com.lifelink.identity.User;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("notifications")
@CompoundIndexes({
        @CompoundIndex(name = "ix_notifications_user_created", def = "{'userId': 1, 'createdAt': -1}"),
        @CompoundIndex(name = "ix_notifications_user_read", def = "{'userId': 1, 'readAt': 1}")
})
public class NotificationDocument {
    @Id private Long id;
    @Indexed(unique = true, name = "uq_notifications_public_id")
    private String publicId;
    private Long userId;
    private String title;
    private String body;
    private String type;
    private Notification.Channel channel;
    private Notification.Status status;
    private Instant readAt;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;

    protected NotificationDocument() { }

    static NotificationDocument fromDomain(Notification value, boolean isNew) {
        NotificationDocument document = new NotificationDocument();
        document.id = value.getId();
        document.publicId = value.getPublicId();
        document.userId = value.getUser().getId();
        document.title = value.getTitle();
        document.body = value.getBody();
        document.type = value.getType();
        document.channel = value.getChannel();
        document.status = value.getStatus();
        document.readAt = value.getReadAt();
        document.createdAt = value.getCreatedAt();
        document.updatedAt = value.getUpdatedAt();
        document.version = isNew ? null : value.getVersion();
        return document;
    }

    Notification toDomain(User user) {
        Notification notification = new Notification(user, title, body, type, channel);
        notification.restoreMongoState(id, publicId, createdAt, updatedAt,
                version == null ? 0 : version, status, readAt);
        return notification;
    }

    Long getUserId() { return userId; }
    Instant getCreatedAt() { return createdAt; }
    Long getVersion() { return version; }
}
