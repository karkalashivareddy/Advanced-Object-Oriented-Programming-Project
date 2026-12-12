package com.lifelink.identity;

import com.lifelink.audit.AuditService;
import com.lifelink.common.PageResponse;
import com.lifelink.common.exception.ResourceNotFoundException;
import com.lifelink.common.exception.UnauthorizedOperationException;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.identity.dto.AuthDtos.UserView;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long MAX_OFFSET = 100_000;
    private static final int MAX_SEARCH_LENGTH = 100;
    private static final Set<String> ALLOWED_SORTS = Set.of("id", "email", "fullName", "status", "createdAt", "updatedAt");

    private final UserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final TenantAccessService tenantAccess;
    private final AuthService authService;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, TenantAccessService tenantAccess,
                       AuthService authService, AuditService auditService) {
        this(userRepository, null, tenantAccess, authService, auditService);
    }

    @Autowired
    public UserService(UserRepository userRepository,
                       OrganizationMembershipRepository membershipRepository,
                       TenantAccessService tenantAccess,
                       AuthService authService,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.tenantAccess = tenantAccess;
        this.authService = authService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserView> list(String search, Pageable pageable) {
        AuthenticatedUser actor = tenantAccess.currentUser();
        tenantAccess.requirePermission(Permission.USER_READ);
        Pageable boundedPageable = boundedPageable(pageable);
        String normalizedSearch = normalizeSearch(search);
        if (actor.isPlatformAdmin()) {
            Page<User> page = normalizedSearch == null
                    ? userRepository.findAll(boundedPageable)
                    : userRepository.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                            normalizedSearch, normalizedSearch, boundedPageable);
            return PageResponse.from(page, authService::toView);
        }

        Set<Long> manageableOrganizations = manageableOrganizationIds(actor);
        if (manageableOrganizations.isEmpty()) {
            return new PageResponse<>(List.of(), boundedPageable.getPageNumber(), boundedPageable.getPageSize(), 0, 0);
        }
        Page<User> page = userRepository.findByMembershipOrganizations(manageableOrganizations,
                normalizedSearch, boundedPageable);
        return PageResponse.from(page, authService::toView);
    }

    private Pageable boundedPageable(Pageable requested) {
        int pageNumber = requested == null || requested.isUnpaged() ? 0 : requested.getPageNumber();
        int requestedSize = requested == null || requested.isUnpaged() ? DEFAULT_PAGE_SIZE : requested.getPageSize();
        int pageSize = Math.max(1, Math.min(requestedSize, MAX_PAGE_SIZE));
        if ((long) pageNumber * pageSize > MAX_OFFSET) {
            throw new ValidationException("User listing page is too far from the start",
                    Map.of("page", "must resolve to an offset of " + MAX_OFFSET + " or less"));
        }

        List<Sort.Order> orders = new ArrayList<>();
        if (requested != null && requested.isPaged()) requested.getSort().forEach(order -> {
            if (!ALLOWED_SORTS.contains(order.getProperty())) {
                throw new ValidationException("Unsupported user sort field",
                        Map.of("sort", "must be one of " + String.join(", ", ALLOWED_SORTS)));
            }
            orders.add(order);
        });
        if (orders.stream().noneMatch(order -> order.getProperty().equals("id"))) {
            orders.add(Sort.Order.asc("id"));
        }
        return PageRequest.of(pageNumber, pageSize, Sort.by(orders));
    }

    private String normalizeSearch(String search) {
        if (search == null || search.isBlank()) return null;
        String normalized = search.trim();
        if (normalized.length() > MAX_SEARCH_LENGTH) {
            throw new ValidationException("User search is too long",
                    Map.of("search", "must be at most " + MAX_SEARCH_LENGTH + " characters"));
        }
        return normalized.toLowerCase(Locale.ROOT);
    }

    @Transactional
    public UserView changeStatus(Long id, User.Status status) {
        AuthenticatedUser actor = tenantAccess.currentUser();
        if (actor.isPlatformAdmin()) {
            tenantAccess.requirePermission(Permission.USER_MANAGE);
        } else {
            tenantAccess.requirePermission(Permission.USER_READ);
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));

        if (!actor.isPlatformAdmin()) {
            List<OrganizationMembership> memberships = membershipRepository.findByUserId(user.getId());
            Set<Long> manageableOrganizations = manageableOrganizationIds(actor);
            boolean inManageableOrganization = memberships.stream()
                    .anyMatch(membership -> manageableOrganizations.contains(membership.getOrganization().getId()));
            if (!inManageableOrganization) {
                throw new UnauthorizedOperationException("User is outside your manageable organizations");
            }
            if (memberships.isEmpty() || user.getRoles().contains(Role.PLATFORM_ADMIN)) {
                throw new UnauthorizedOperationException("Global accounts cannot be managed by organization administrators");
            }
        }

        switch (status) {
            case ACTIVE -> user.activate();
            case LOCKED -> user.lock();
            case DISABLED -> user.disable();
            case PENDING_VERIFICATION -> user.markPendingVerification();
        }
        if (status != User.Status.ACTIVE) {
            authService.revokeAllForUser(user);
        }
        auditService.record("USER_STATUS", "USER", user.getPublicId(), null, "SUCCESS",
                Map.of("status", status.name()));
        return authService.toView(user);
    }

    private Set<Long> manageableOrganizationIds(AuthenticatedUser actor) {
        return actor.organizationIds().stream()
                .filter(organizationId -> hasUserManageAtOrganization(actor, organizationId))
                .collect(Collectors.toSet());
    }

    /**
     * USER_MANAGE is currently only granted to platform-wide roles. An explicit
     * BLOOD_BANK_ADMIN membership is the organization-scoped equivalent used here.
     */
    private boolean hasUserManageAtOrganization(AuthenticatedUser actor, Long organizationId) {
        return actor.isPlatformAdmin()
                || actor.hasPermissionForOrganization(Permission.USER_MANAGE, organizationId)
                || actor.hasOrganizationRole(organizationId, Role.BLOOD_BANK_ADMIN);
    }
}
