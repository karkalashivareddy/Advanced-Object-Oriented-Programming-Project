package com.lifelink.reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository {
    Optional<Reservation> findById(Long id);
    List<Reservation> findAll();
    Reservation save(Reservation reservation);
    default Reservation saveAndFlush(Reservation reservation) { return save(reservation); }
    Optional<Reservation> findByIdempotencyKey(String idempotencyKey);
    List<Reservation> findExpired(Instant now);
    List<Reservation> findByRequestId(Long requestId);
    long countByStatus(Reservation.Status status);
    long countByOrganizationIdAndStatus(Long organizationId, Reservation.Status status);
    void markActiveUnit(Long id);
    void clearActiveUnit(Long id);
    default void clearActiveUnit(Reservation reservation) { clearActiveUnit(reservation.getId()); }
}
