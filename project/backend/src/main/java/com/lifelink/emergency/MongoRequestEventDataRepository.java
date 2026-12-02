package com.lifelink.emergency;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoRequestEventDataRepository extends MongoRepository<RequestEventDocument, Long> {
    List<RequestEventDocument> findByRequestIdOrderByOccurredAtDesc(Long requestId);
}
