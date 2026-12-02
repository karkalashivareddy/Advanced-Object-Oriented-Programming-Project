package com.lifelink.donor;

import java.util.List;
import java.util.Optional;

public interface DonationRepository {
    Donation save(Donation donation);
    Optional<Donation> findById(Long id);
    List<Donation> findByOrganizationIdOrderByDonatedAtDesc(Long organizationId);
    List<Donation> findByDonorIdOrderByDonatedAtDesc(Long donorId);
    boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId);
}
