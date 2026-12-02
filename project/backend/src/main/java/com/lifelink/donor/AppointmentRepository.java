package com.lifelink.donor;

import java.util.List;
import java.util.Optional;

public interface AppointmentRepository {
    Optional<Appointment> findById(Long id);
    Appointment save(Appointment appointment);
    List<Appointment> findByDonorIdOrderByScheduledAtDesc(Long donorId);
    List<Appointment> findByOrganizationIdOrderByScheduledAtDesc(Long organizationId);
    boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId);
}
