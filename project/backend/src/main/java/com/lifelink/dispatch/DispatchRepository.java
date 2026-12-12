package com.lifelink.dispatch;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DispatchRepository {
    Optional<Dispatch> findById(Long id);
    List<Dispatch> findAll();
    Page<Dispatch> findPageByOrganizations(Collection<Long> organizationIds, Dispatch.Status status,
            Long organizationId, Long reservationId, Long requestId, String search, Pageable pageable);
    Page<Dispatch> findPageUnscoped(Dispatch.Status status, Long organizationId,
            Long reservationId, Long requestId, String search, Pageable pageable);
    Dispatch save(Dispatch dispatch);
    default Dispatch saveAndFlush(Dispatch dispatch) { return save(dispatch); }
    long count();
    Optional<Dispatch> findByIdempotencyKey(String idempotencyKey);
    boolean existsByReservationId(Long reservationId);
    List<Dispatch> findByRequestId(Long requestId);
    long countByStatus(Dispatch.Status status);
    long countByOrganizationIdAndStatus(Long organizationId, Dispatch.Status status);
}
