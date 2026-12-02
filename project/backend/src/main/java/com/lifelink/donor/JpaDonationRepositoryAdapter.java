package com.lifelink.donor;

import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaDonationRepositoryAdapter implements DonationRepository {
    private final JpaDonationDataRepository repository;
    public JpaDonationRepositoryAdapter(JpaDonationDataRepository repository) { this.repository = repository; }
    @Override public Donation save(Donation donation) { return repository.save(donation); }
    @Override public Optional<Donation> findById(Long id) { return repository.findById(id); }
    @Override public List<Donation> findByOrganizationIdOrderByDonatedAtDesc(Long organizationId) {
        return repository.findByOrganizationIdOrderByDonatedAtDesc(organizationId);
    }
    @Override public List<Donation> findByDonorIdOrderByDonatedAtDesc(Long donorId) {
        return repository.findByDonorIdOrderByDonatedAtDesc(donorId);
    }
    @Override public boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId) {
        return repository.existsByDonorIdAndOrganizationId(donorId, organizationId);
    }
}
