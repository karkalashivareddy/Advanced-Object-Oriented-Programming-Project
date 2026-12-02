package com.lifelink.donor;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaDonationDataRepository extends JpaRepository<Donation, Long> {
    List<Donation> findByOrganizationIdOrderByDonatedAtDesc(Long organizationId);
    List<Donation> findByDonorIdOrderByDonatedAtDesc(Long donorId);
    boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId);
}
