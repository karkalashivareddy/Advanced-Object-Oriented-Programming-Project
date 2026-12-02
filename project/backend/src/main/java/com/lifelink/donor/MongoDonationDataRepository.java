package com.lifelink.donor;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoDonationDataRepository extends MongoRepository<DonationDocument, Long> {
}
