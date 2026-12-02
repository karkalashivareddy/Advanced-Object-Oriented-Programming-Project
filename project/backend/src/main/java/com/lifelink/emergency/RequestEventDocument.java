package com.lifelink.emergency;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "request_events")
class RequestEventDocument {
    @Id private Long id;
    private String publicId;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
    private Long requestId;
    private String action;
    private String notes;
    private Long actorId;
    private Instant occurredAt;
    protected RequestEventDocument() { }
    static RequestEventDocument fromDomain(RequestEvent event, boolean isNew) {
        RequestEventDocument document = new RequestEventDocument();
        document.id = event.getId();
        document.publicId = event.getPublicId();
        document.createdAt = event.getCreatedAt();
        document.updatedAt = event.getUpdatedAt();
        document.version = isNew ? null : event.getVersion();
        document.requestId = event.getRequest().getId();
        document.action = event.getAction();
        document.notes = event.getNotes();
        document.actorId = event.getActorId();
        document.occurredAt = event.getOccurredAt();
        return document;
    }
    RequestEvent toDomain(EmergencyRequest request) {
        RequestEvent event = new RequestEvent();
        event.restoreMongoState(request, action, notes, actorId, occurredAt, id, publicId, createdAt, updatedAt,
                version == null ? 0 : version);
        return event;
    }
    void updateMetadataFrom(RequestEvent event) {
        event.restoreMongoMetadata(id, publicId, createdAt, updatedAt, version == null ? 0 : version);
    }
    Long getRequestId() { return requestId; }
}
