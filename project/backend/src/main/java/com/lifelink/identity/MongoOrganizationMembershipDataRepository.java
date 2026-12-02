package com.lifelink.identity;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoOrganizationMembershipDataRepository
        extends MongoRepository<OrganizationMembershipDocument, Long> {
    List<OrganizationMembershipDocument> findByUserId(Long userId);
    List<OrganizationMembershipDocument> findByOrganizationId(Long organizationId);
    boolean existsByUserIdAndOrganizationId(Long userId, Long organizationId);
}
