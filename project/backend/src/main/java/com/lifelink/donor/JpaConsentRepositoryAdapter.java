package com.lifelink.donor;

import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaConsentRepositoryAdapter implements ConsentRepository {
    private final JpaConsentRecordDataRepository repository;
    public JpaConsentRepositoryAdapter(JpaConsentRecordDataRepository repository) { this.repository = repository; }
    @Override public ConsentRecord save(ConsentRecord consent) { return repository.save(consent); }
    @Override public Optional<ConsentRecord> findById(Long id) { return repository.findById(id); }
    @Override public List<ConsentRecord> findByDonorId(Long donorId) { return repository.findByDonorId(donorId); }
    @Override public List<ConsentRecord> findByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(
            Long donorId, String type) {
        return repository.findByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(donorId, type);
    }
    @Override public boolean existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(Long donorId, String type) {
        return repository.existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(donorId, type);
    }
}
