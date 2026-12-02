package com.lifelink.donor;

import java.util.List;
import java.util.Optional;

public interface ConsentRepository {
    ConsentRecord save(ConsentRecord consent);
    Optional<ConsentRecord> findById(Long id);
    List<ConsentRecord> findByDonorId(Long donorId);
    List<ConsentRecord> findByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(Long donorId, String type);
    boolean existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(Long donorId, String type);
}
