package com.lifelink.dispatch;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaDispatchDataRepository extends JpaRepository<Dispatch, Long> {
    Optional<Dispatch> findByIdempotencyKey(String idempotencyKey);
    boolean existsByReservationId(Long reservationId);
    List<Dispatch> findByRequestId(Long requestId);
    long countByStatus(Dispatch.Status status);
    long countByOrganizationIdAndStatus(Long organizationId, Dispatch.Status status);
}
