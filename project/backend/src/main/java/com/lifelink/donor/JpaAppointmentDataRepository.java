package com.lifelink.donor;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaAppointmentDataRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByDonorIdOrderByScheduledAtDesc(Long donorId);
    List<Appointment> findByOrganizationIdOrderByScheduledAtDesc(Long organizationId);
    boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId);
}
