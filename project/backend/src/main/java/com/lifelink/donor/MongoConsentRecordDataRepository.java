package com.lifelink.donor;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoConsentRecordDataRepository extends MongoRepository<ConsentRecordDocument, Long> {
}
