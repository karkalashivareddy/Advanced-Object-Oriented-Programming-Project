package com.lifelink.identity;

import java.util.List;

public interface OrganizationMembershipRepository {
    OrganizationMembership save(OrganizationMembership membership);
    List<OrganizationMembership> findByUserId(Long userId);
    List<OrganizationMembership> findByOrganizationId(Long organizationId);
    boolean existsByUserIdAndOrganizationId(Long userId, Long organizationId);
}
