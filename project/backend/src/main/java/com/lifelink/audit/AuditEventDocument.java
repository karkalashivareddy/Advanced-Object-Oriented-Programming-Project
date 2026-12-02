package com.lifelink.audit;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("audit_events")
@CompoundIndexes({
        @CompoundIndex(name = "ix_audit_org_time", def = "{'organizationId': 1, 'occurredAt': -1}"),
        @CompoundIndex(name = "ix_audit_actor_time", def = "{'actorId': 1, 'occurredAt': -1}")
})
public class AuditEventDocument {
    @Id private Long id;
    private Long actorId;
    private Long organizationId;
    private String action;
    private String targetType;
    private String targetId;
    @Indexed(name = "ix_audit_correlation")
    private String correlationId;
    private String metadata;
    private String outcome;
    private Instant occurredAt;

    protected AuditEventDocument() { }

    static AuditEventDocument fromDomain(AuditEvent event) {
        AuditEventDocument document = new AuditEventDocument();
        document.id = event.getId();
        document.actorId = event.getActorId();
        document.organizationId = event.getOrganizationId();
        document.action = event.getAction();
        document.targetType = event.getTargetType();
        document.targetId = event.getTargetId();
        document.correlationId = event.getCorrelationId();
        document.metadata = event.getMetadata();
        document.outcome = event.getOutcome();
        document.occurredAt = event.getOccurredAt();
        return document;
    }

    AuditEvent toDomain() {
        AuditEvent event = new AuditEvent(actorId, organizationId, action, targetType,
                targetId, correlationId, metadata, outcome);
        event.restoreMongoState(id, actorId, organizationId, action, targetType,
                targetId, correlationId, metadata, outcome, occurredAt);
        return event;
    }

    Long getId() { return id; }
    Instant getOccurredAt() { return occurredAt; }
}
