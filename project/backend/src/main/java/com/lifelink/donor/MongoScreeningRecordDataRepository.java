package com.lifelink.donor;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoScreeningRecordDataRepository extends MongoRepository<ScreeningRecordDocument, Long> {
}
