package com.lifelink.donor;

import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaAppointmentRepositoryAdapter implements AppointmentRepository {
    private final JpaAppointmentDataRepository repository;

    public JpaAppointmentRepositoryAdapter(JpaAppointmentDataRepository repository) {
        this.repository = repository;
    }

    @Override public Optional<Appointment> findById(Long id) { return repository.findById(id); }
    @Override public Appointment save(Appointment appointment) { return repository.save(appointment); }
    @Override public List<Appointment> findByDonorIdOrderByScheduledAtDesc(Long donorId) {
        return repository.findByDonorIdOrderByScheduledAtDesc(donorId);
    }
    @Override public List<Appointment> findByOrganizationIdOrderByScheduledAtDesc(Long organizationId) {
        return repository.findByOrganizationIdOrderByScheduledAtDesc(organizationId);
    }
    @Override public boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId) {
        return repository.existsByDonorIdAndOrganizationId(donorId, organizationId);
    }
}
