package com.lifelink.emergency;

import java.time.Instant;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
class MongoRequestEventRepositoryAdapter implements RequestEventRepository {
    private final MongoRequestEventDataRepository repository;
    private final EmergencyRequestRepository requests;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequences;

    MongoRequestEventRepositoryAdapter(MongoRequestEventDataRepository repository, EmergencyRequestRepository requests,
            com.lifelink.persistence.mongo.MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.requests = requests;
        this.sequences = sequences;
    }
    @Override public RequestEvent save(RequestEvent event) {
        boolean isNew = event.getId() == null;
        if (isNew) event.assignMongoGeneratedId(sequences.next(RequestEvent.class.getName()));
        event.prepareMongoPersistence(Instant.now());
        RequestEventDocument saved = repository.save(RequestEventDocument.fromDomain(event, isNew));
        saved.updateMetadataFrom(event);
        return event;
    }
    @Override public List<RequestEvent> findByRequestIdOrderByOccurredAtDesc(Long requestId) {
        return repository.findByRequestIdOrderByOccurredAtDesc(requestId).stream().map(document -> {
            EmergencyRequest request = requests.findById(document.getRequestId())
                    .orElseThrow(() -> new IllegalStateException("Request event references a missing request"));
            return document.toDomain(request);
        }).toList();
    }
}
