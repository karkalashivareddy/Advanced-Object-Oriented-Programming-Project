package com.lifelink.emergency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lifelink.audit.AuditService;
import com.lifelink.common.PageResponse;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.identity.AuthenticatedUser;
import com.lifelink.identity.Permission;
import com.lifelink.identity.Role;
import com.lifelink.identity.TenantAccessService;
import com.lifelink.notification.NotificationService;
import com.lifelink.organization.OrganizationRepository;
import com.lifelink.reservation.ReservationService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class EmergencyRequestListTest {
    private final EmergencyRequestRepository repository = mock(EmergencyRequestRepository.class);
    private final TenantAccessService tenantAccess = new TenantAccessService();
    private final EmergencyRequestService service = new EmergencyRequestService(
            repository,
            mock(RequestEventRepository.class),
            mock(OrganizationRepository.class),
            tenantAccess,
            mock(AuditService.class),
            mock(NotificationService.class),
            mock(ReservationService.class),
            mock(EmergencyRequestService.LifecycleBatches.class));

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void organizationReadScopeStatusPrioritySearchAndPageSizeArePassedToRepository() {
        authenticate(new AuthenticatedUser(1L, "hospital@example.test", "Hospital Staff",
                Set.of(), Set.of(Permission.REQUEST_READ), Set.of(11L, 22L),
                Set.of(new AuthenticatedUser.OrganizationRole(11L, "Hospital", Role.HOSPITAL_ADMIN),
                        new AuthenticatedUser.OrganizationRole(22L, "Donor Org", Role.DONOR))));
        when(repository.findPageByOrganizations(any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> Page.empty(invocation.getArgument(4)));

        PageResponse<com.lifelink.emergency.dto.RequestDtos.View> result = service.list(EmergencyRequest.Status.APPROVED,
                EmergencyRequest.Priority.CRITICAL, "  LL-ER  ",
                PageRequest.of(2, 150, Sort.by(Sort.Order.desc("priority"))));

        ArgumentCaptor<java.util.Collection<Long>> organizationIds = ArgumentCaptor.forClass(java.util.Collection.class);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findPageByOrganizations(organizationIds.capture(), eq(EmergencyRequest.Status.APPROVED),
                eq(EmergencyRequest.Priority.CRITICAL), eq("ll-er"), pageable.capture());
        assertEquals(Set.of(11L), Set.copyOf(organizationIds.getValue()));
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(100, pageable.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, pageable.getValue().getSort().getOrderFor("priority").getDirection());
        assertEquals(Sort.Direction.ASC, pageable.getValue().getSort().getOrderFor("id").getDirection());
        assertEquals(100, result.size());
    }

    @Test
    void platformAdminUsesUnscopedDatabaseQueryAndRequiredByDefaultSort() {
        authenticate(new AuthenticatedUser(2L, "platform@example.test", "Platform Admin",
                Set.of(Role.PLATFORM_ADMIN), Set.of(Permission.REQUEST_READ), Set.of(), Set.of()));
        when(repository.findPageUnscoped(any(), any(), any(), any()))
                .thenAnswer(invocation -> Page.empty(invocation.getArgument(3)));

        PageResponse<com.lifelink.emergency.dto.RequestDtos.View> result = service.list(null, null, null,
                PageRequest.of(0, 20));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findPageUnscoped(isNull(), isNull(), isNull(), pageable.capture());
        assertEquals(Sort.Direction.ASC, pageable.getValue().getSort().getOrderFor("requiredBy").getDirection());
        assertEquals(Sort.Direction.ASC, pageable.getValue().getSort().getOrderFor("id").getDirection());
        assertEquals(0, result.totalElements());
    }

    @Test
    void userWithoutRequestReadOnAnyMembershipGetsEmptyPageWithoutRepositoryRead() {
        authenticate(new AuthenticatedUser(3L, "donor@example.test", "Donor",
                Set.of(), Set.of(Permission.REQUEST_READ), Set.of(22L),
                Set.of(new AuthenticatedUser.OrganizationRole(22L, "Donor Org", Role.DONOR))));

        PageResponse<com.lifelink.emergency.dto.RequestDtos.View> result = service.list(null, null, null,
                PageRequest.of(0, 20));

        assertTrue(result.content().isEmpty());
        assertEquals(0, result.totalElements());
        verify(repository, never()).findPageByOrganizations(any(), any(), any(), any(), any());
        verify(repository, never()).findPageUnscoped(any(), any(), any(), any());
    }

    @Test
    void unsafeSortAndOversizedSearchAreRejectedBeforeRepositoryRead() {
        authenticate(new AuthenticatedUser(4L, "platform@example.test", "Platform Admin",
                Set.of(Role.PLATFORM_ADMIN), Set.of(Permission.REQUEST_READ), Set.of(), Set.of()));

        assertThrows(ValidationException.class, () -> service.list(null, null, null,
                PageRequest.of(0, 20, Sort.by("reason"))));
        assertThrows(ValidationException.class, () -> service.list(null, null, "x".repeat(101),
                PageRequest.of(0, 20)));
        assertThrows(ValidationException.class, () -> service.list(null, null, null,
                PageRequest.of(1_001, 100)));
        verify(repository, never()).findPageUnscoped(any(), any(), any(), any());
    }

    private void authenticate(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
