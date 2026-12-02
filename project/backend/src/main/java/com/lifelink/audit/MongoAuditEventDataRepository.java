package com.lifelink.audit;

import org.springframework.data.mongodb.repository.MongoRepository;

interface MongoAuditEventDataRepository extends MongoRepository<AuditEventDocument, Long> {
}
