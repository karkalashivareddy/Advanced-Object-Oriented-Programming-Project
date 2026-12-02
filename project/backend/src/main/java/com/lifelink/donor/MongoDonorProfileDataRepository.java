package com.lifelink.donor;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoDonorProfileDataRepository extends MongoRepository<DonorProfileDocument, Long> {
}
