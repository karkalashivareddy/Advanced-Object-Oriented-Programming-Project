package com.lifelink.dispatch;

import java.util.List;
import java.util.Optional;

public interface DispatchRepository {
    Optional<Dispatch> findById(Long id);
    List<Dispatch> findAll();
    Dispatch save(Dispatch dispatch);
    default Dispatch saveAndFlush(Dispatch dispatch) { return save(dispatch); }
    long count();
    Optional<Dispatch> findByIdempotencyKey(String idempotencyKey);
    boolean existsByReservationId(Long reservationId);
    List<Dispatch> findByRequestId(Long requestId);
    long countByStatus(Dispatch.Status status);
    long countByOrganizationIdAndStatus(Long organizationId, Dispatch.Status status);
}
