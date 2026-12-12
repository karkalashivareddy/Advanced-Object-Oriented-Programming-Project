package com.lifelink.identity;

import java.util.Optional;
import java.util.Collection;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaUserRepositoryAdapter implements UserRepository {
    private final JpaUserDataRepository repository;

    public JpaUserRepositoryAdapter(JpaUserDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<User> findById(Long id) {
        return repository.findById(id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email);
    }

    @Override
    public User save(User user) {
        return repository.save(user);
    }

    @Override
    public Page<User> findAll(Pageable pageable) {
        return repository.findAll(pageable);
    }

    @Override
    public Page<User> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String email, String fullName, Pageable pageable) {
        return repository.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                email, fullName, pageable);
    }

    @Override
    public Page<User> findByMembershipOrganizations(Collection<Long> organizationIds, String search,
                                                     Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        return repository.findByMembershipOrganizations(organizationIds, search, pageable);
    }
}
