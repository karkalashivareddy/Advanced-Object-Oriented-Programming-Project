package com.lifelink.dispatch;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoDispatchDataRepository extends MongoRepository<DispatchDocument, Long> {
    Optional<DispatchDocument> findByIdempotencyKey(String idempotencyKey);
    boolean existsByReservationId(Long reservationId);
    List<DispatchDocument> findByRequestId(Long requestId);
}
