package com.lifelink.reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaReservationDataRepository extends JpaRepository<Reservation, Long>,
        JpaSpecificationExecutor<Reservation> {
    Optional<Reservation> findByIdempotencyKey(String idempotencyKey);
    @Query("""
            select r from Reservation r
            where r.status in (com.lifelink.reservation.Reservation$Status.ACTIVE,
                               com.lifelink.reservation.Reservation$Status.CONFIRMED)
              and r.expiresAt < :now
            """)
    List<Reservation> findExpired(@Param("now") Instant now);
    List<Reservation> findByRequestId(Long requestId);
    long countByStatus(Reservation.Status status);
    long countByOrganizationIdAndStatus(Long organizationId, Reservation.Status status);
    @Modifying
    @Query(value = "UPDATE reservations SET active_unit_id = blood_unit_id WHERE id = :id", nativeQuery = true)
    void markActiveUnit(@Param("id") Long id);
    @Modifying
    @Query(value = "UPDATE reservations SET active_unit_id = NULL WHERE id = :id", nativeQuery = true)
    void clearActiveUnit(@Param("id") Long id);
}
