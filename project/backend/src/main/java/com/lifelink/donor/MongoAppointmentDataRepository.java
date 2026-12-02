package com.lifelink.donor;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoAppointmentDataRepository extends MongoRepository<AppointmentDocument, Long> {
    List<AppointmentDocument> findByDonorIdOrderByScheduledAtDesc(Long donorId);
    List<AppointmentDocument> findByOrganizationIdOrderByScheduledAtDesc(Long organizationId);
    boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId);
}
