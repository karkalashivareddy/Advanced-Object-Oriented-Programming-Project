package com.lifelink.identity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaUserDataRepository extends JpaRepository<User, Long> {
    java.util.Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    Page<User> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String email, String fullName, Pageable pageable);
    @Query(value = "select distinct u from User u join OrganizationMembership m on m.user = u "
            + "where m.organization.id in :organizationIds and (:search is null "
            + "or lower(u.email) like lower(concat('%', :search, '%')) "
            + "or lower(u.fullName) like lower(concat('%', :search, '%'))) ",
            countQuery = "select count(distinct u.id) from User u join OrganizationMembership m on m.user = u "
                    + "where m.organization.id in :organizationIds and (:search is null "
                    + "or lower(u.email) like lower(concat('%', :search, '%')) "
                    + "or lower(u.fullName) like lower(concat('%', :search, '%'))) ")
    Page<User> findByMembershipOrganizations(@Param("organizationIds") Collection<Long> organizationIds,
                                             @Param("search") String search, Pageable pageable);
}
