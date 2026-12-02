package com.lifelink.donor;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaConsentRecordDataRepository extends JpaRepository<ConsentRecord, Long> {
    List<ConsentRecord> findByDonorId(Long donorId);
    List<ConsentRecord> findByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(Long donorId, String type);
    boolean existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(Long donorId, String type);
}
