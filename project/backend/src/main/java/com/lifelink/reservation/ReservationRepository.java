package com.lifelink.reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReservationRepository {
    Optional<Reservation> findById(Long id);
    List<Reservation> findAll();
    Page<Reservation> findPageByOrganizations(java.util.Collection<Long> organizationIds,
            Reservation.Status status, Long organizationId, Long unitId, Long requestId, String search,
            Pageable pageable);
    Page<Reservation> findPageUnscoped(Reservation.Status status, Long organizationId, Long unitId,
            Long requestId, String search, Pageable pageable);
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
