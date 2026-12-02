package com.lifelink.donor;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaScreeningRepositoryAdapter implements ScreeningRepository {
    private final JpaScreeningRecordDataRepository repository;
    public JpaScreeningRepositoryAdapter(JpaScreeningRecordDataRepository repository) { this.repository = repository; }
    @Override public ScreeningRecord save(ScreeningRecord screening) { return repository.save(screening); }
    @Override public List<ScreeningRecord> findByDonationId(Long donationId) {
        return repository.findByDonationId(donationId);
    }
    @Override public List<ScreeningRecord> findByDonationIdOrderByCreatedAtDesc(Long donationId) {
        return repository.findByDonationIdOrderByCreatedAtDesc(donationId);
    }
}
