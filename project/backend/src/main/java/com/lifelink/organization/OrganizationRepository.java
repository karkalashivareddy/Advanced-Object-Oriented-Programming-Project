package com.lifelink.organization;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OrganizationRepository {
    Optional<Organization> findById(Long id);
    Organization save(Organization organization);
    Page<Organization> findAll(Pageable pageable);
    long count();
    Optional<Organization> findByRegistrationCode(String registrationCode);
    List<Organization> findByActiveTrue();

    Page<Organization> findByIdInForPage(Collection<Long> organizationIds, Pageable pageable);
    List<Long> findLowStockIds(Collection<Long> organizationIds, int threshold);
    List<Long> findAllLowStockIds(int threshold);
}
