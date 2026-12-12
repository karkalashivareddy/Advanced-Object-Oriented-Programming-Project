package com.lifelink.emergency;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EmergencyRequestRepository {
    Optional<EmergencyRequest> findById(Long id);
    Optional<EmergencyRequest> findByIdForUpdate(Long id);
    List<EmergencyRequest> findAll();
    Page<EmergencyRequest> findPageByOrganizations(Collection<Long> organizationIds,
            EmergencyRequest.Status status, EmergencyRequest.Priority priority, String search, Pageable pageable);
    Page<EmergencyRequest> findPageUnscoped(EmergencyRequest.Status status,
            EmergencyRequest.Priority priority, String search, Pageable pageable);
    EmergencyRequest save(EmergencyRequest request);
    default EmergencyRequest saveAndFlush(EmergencyRequest request) { return save(request); }
    long countByStatus(EmergencyRequest.Status status);
    long countByRequestingOrganizationIdAndStatus(Long organizationId, EmergencyRequest.Status status);
    List<Long> findExpirableIds(Instant now, Collection<EmergencyRequest.Status> statuses);
}
