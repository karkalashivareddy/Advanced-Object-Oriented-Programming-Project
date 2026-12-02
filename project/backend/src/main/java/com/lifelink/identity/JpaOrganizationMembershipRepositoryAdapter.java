package com.lifelink.identity;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaOrganizationMembershipRepositoryAdapter implements OrganizationMembershipRepository {
    private final JpaOrganizationMembershipDataRepository repository;

    public JpaOrganizationMembershipRepositoryAdapter(JpaOrganizationMembershipDataRepository repository) {
        this.repository = repository;
    }

    @Override public OrganizationMembership save(OrganizationMembership membership) {
        return repository.save(membership);
    }
    @Override public List<OrganizationMembership> findByUserId(Long userId) {
        return repository.findByUserId(userId);
    }
    @Override public List<OrganizationMembership> findByOrganizationId(Long organizationId) {
        return repository.findByOrganizationId(organizationId);
    }
    @Override public boolean existsByUserIdAndOrganizationId(Long userId, Long organizationId) {
        return repository.existsByUserIdAndOrganizationId(userId, organizationId);
    }
}
