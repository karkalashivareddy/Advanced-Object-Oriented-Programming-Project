package com.lifelink.emergency;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmergencyRequestRepository {
    Optional<EmergencyRequest> findById(Long id);
    Optional<EmergencyRequest> findByIdForUpdate(Long id);
    List<EmergencyRequest> findAll();
    EmergencyRequest save(EmergencyRequest request);
    default EmergencyRequest saveAndFlush(EmergencyRequest request) { return save(request); }
    long countByStatus(EmergencyRequest.Status status);
    long countByRequestingOrganizationIdAndStatus(Long organizationId, EmergencyRequest.Status status);
    List<Long> findExpirableIds(Instant now, Collection<EmergencyRequest.Status> statuses);
}
