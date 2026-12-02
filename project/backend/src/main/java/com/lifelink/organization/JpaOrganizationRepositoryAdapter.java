package com.lifelink.organization;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaOrganizationRepositoryAdapter implements OrganizationRepository {
    private final JpaOrganizationDataRepository repository;

    public JpaOrganizationRepositoryAdapter(JpaOrganizationDataRepository repository) {
        this.repository = repository;
    }

    @Override public Optional<Organization> findById(Long id) { return repository.findById(id); }
    @Override public Organization save(Organization organization) { return repository.save(organization); }
    @Override public Page<Organization> findAll(Pageable pageable) { return repository.findAll(pageable); }
    @Override public long count() { return repository.count(); }
    @Override public Optional<Organization> findByRegistrationCode(String code) {
        return repository.findByRegistrationCode(code);
    }
    @Override public List<Organization> findByActiveTrue() { return repository.findByActiveTrue(); }
    @Override public Page<Organization> findByIdInForPage(Collection<Long> ids, Pageable pageable) {
        return repository.findByIdInForPage(ids, pageable);
    }
    @Override public List<Long> findLowStockIds(Collection<Long> ids, int threshold) {
        return repository.findLowStockIds(ids, threshold);
    }
    @Override public List<Long> findAllLowStockIds(int threshold) {
        return repository.findAllLowStockIds(threshold);
    }
}
