package com.lifelink.reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoReservationDataRepository extends MongoRepository<ReservationDocument, Long> {
    Optional<ReservationDocument> findByIdempotencyKey(String idempotencyKey);
    List<ReservationDocument> findByRequestId(Long requestId);
    List<ReservationDocument> findByStatusInAndExpiresAtBefore(List<Reservation.Status> statuses, Instant now);
}
