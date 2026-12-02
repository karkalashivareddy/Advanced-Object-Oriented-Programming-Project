package com.lifelink.organization;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoOrganizationDataRepository extends MongoRepository<OrganizationDocument, Long> {
    Optional<OrganizationDocument> findByRegistrationCode(String registrationCode);
    List<OrganizationDocument> findByActiveTrue();
    Page<OrganizationDocument> findByIdInOrderByIdAsc(Collection<Long> ids, Pageable pageable);
}
