package com.lifelink.emergency;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoEmergencyRequestDataRepository extends MongoRepository<EmergencyRequestDocument, Long> {
    List<EmergencyRequestDocument> findByStatus(EmergencyRequest.Status status);
}
