package com.lifelink.reservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lifelink.allocation.CompatibilitySpecification;
import com.lifelink.audit.AuditService;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.dispatch.DispatchRepository;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.identity.AuthenticatedUser;
import com.lifelink.identity.Permission;
import com.lifelink.identity.Role;
import com.lifelink.identity.TenantAccessService;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.inventory.InventoryMovementRepository;
import com.lifelink.inventory.InventoryService.LifecycleBatches;
import com.lifelink.organization.OrganizationRepository;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class ReservationListTest {
    private final ReservationRepository repository = mock(ReservationRepository.class);
    private final TenantAccessService tenantAccess = new TenantAccessService();
    private final ReservationService service = new ReservationService(repository, mock(BloodUnitRepository.class),
            mock(EmergencyRequestRepository.class), mock(OrganizationRepository.class),
            mock(InventoryMovementRepository.class), mock(DispatchRepository.class), tenantAccess,
            mock(AuditService.class), mock(CompatibilitySpecification.class), mock(LifecycleBatches.class),
            mock(IdempotencyStore.class));

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test
    void listUsesReadableTenantFiltersAndCapsPageSize() {
        AuthenticatedUser actor = new AuthenticatedUser(1L, "bank@example.test", "Bank Staff", Set.of(),
                Set.of(Permission.RESERVATION_READ), Set.of(10L, 20L),
                Set.of(new AuthenticatedUser.OrganizationRole(10L, "Bank", Role.BLOOD_BANK_ADMIN),
                        new AuthenticatedUser.OrganizationRole(20L, "Other", Role.DONOR)));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, actor.getAuthorities()));
        when(repository.findPageByOrganizations(any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(call -> Page.empty(call.getArgument(6)));

        var result = service.list(Reservation.Status.ACTIVE, 10L, 12L, 14L, " RES-1 ",
                PageRequest.of(2, 150, Sort.by(Sort.Order.desc("status"))));

        ArgumentCaptor<java.util.Collection<Long>> orgs = ArgumentCaptor.forClass(java.util.Collection.class);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findPageByOrganizations(orgs.capture(), eq(Reservation.Status.ACTIVE), eq(10L),
                eq(12L), eq(14L), eq("RES-1"), page.capture());
        assertEquals(Set.of(10L), Set.copyOf(orgs.getValue()));
        assertEquals(100, page.getValue().getPageSize());
        assertEquals(Sort.Direction.ASC, page.getValue().getSort().getOrderFor("id").getDirection());
        assertEquals(100, result.size());
    }

    @Test
    void rejectsPageOffsetsOverOneHundredThousandBeforeRepositoryRead() {
        AuthenticatedUser actor = new AuthenticatedUser(2L, "admin@example.test", "Platform Admin",
                Set.of(Role.PLATFORM_ADMIN), Set.of(Permission.RESERVATION_READ), Set.of(), Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, actor.getAuthorities()));

        assertThrows(ValidationException.class, () -> service.list(null, null, null, null, null,
                PageRequest.of(1_001, 100)));
        verify(repository, never()).findPageUnscoped(any(), any(), any(), any(), any(), any());
    }
}
