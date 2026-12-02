package com.lifelink.inventory;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoBloodUnitDataRepository extends MongoRepository<BloodUnitDocument, Long> {
    List<BloodUnitDocument> findByDonationId(Long donationId);
    Optional<BloodUnitDocument> findByUnitNumber(String unitNumber);
}
