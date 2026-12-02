package com.lifelink.donor;

import java.util.List;

public interface ScreeningRepository {
    ScreeningRecord save(ScreeningRecord screening);
    List<ScreeningRecord> findByDonationId(Long donationId);
    List<ScreeningRecord> findByDonationIdOrderByCreatedAtDesc(Long donationId);
}
