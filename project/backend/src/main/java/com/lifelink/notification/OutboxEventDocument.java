package com.lifelink.notification;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("outbox_events")
@CompoundIndexes({
        @CompoundIndex(name = "ix_outbox_due", def = "{'status': 1, 'nextAttemptAt': 1}"),
        @CompoundIndex(name = "ix_outbox_lease", def = "{'status': 1, 'leaseUntil': 1}")
})
public class OutboxEventDocument {
    @Id private Long id;
    @Indexed(unique = true, name = "uq_outbox_event_id")
    private String eventId;
    private String topic;
    private String payload;
    private OutboxEvent.Status status;
    private int attempts;
    private Instant nextAttemptAt;
    private Instant leaseUntil;
    private String lastError;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;

    protected OutboxEventDocument() { }

    static OutboxEventDocument fromDomain(OutboxEvent event, boolean isNew) {
        OutboxEventDocument document = new OutboxEventDocument();
        document.id = event.getId();
        document.eventId = event.getEventId();
        document.topic = event.getTopic();
        document.payload = event.getPayload();
        document.status = event.getStatus();
        document.attempts = event.getAttempts();
        document.nextAttemptAt = event.getNextAttemptAt();
        document.leaseUntil = event.getLeaseUntil();
        document.lastError = event.getLastError();
        document.publicId = event.getPublicId();
        document.createdAt = event.getCreatedAt();
        document.updatedAt = event.getUpdatedAt();
        document.version = isNew ? null : event.getVersion();
        return document;
    }

    OutboxEvent toDomain() {
        OutboxEvent event = new OutboxEvent(topic, payload);
        event.restoreMongoState(id, publicId, createdAt, updatedAt,
                version == null ? 0 : version, eventId, status, attempts,
                nextAttemptAt, leaseUntil, lastError);
        return event;
    }
}
