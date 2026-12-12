package com.lifelink.dispatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lifelink.audit.AuditService;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.emergency.EmergencyRequestService;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.identity.AuthenticatedUser;
import com.lifelink.identity.Permission;
import com.lifelink.identity.Role;
import com.lifelink.identity.TenantAccessService;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.inventory.InventoryMovementRepository;
import com.lifelink.notification.NotificationService;
import com.lifelink.reservation.IdempotencyStore;
import com.lifelink.reservation.ReservationRepository;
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

class DispatchListTest {
    private final DispatchRepository repository = mock(DispatchRepository.class);
    private final TenantAccessService tenantAccess = new TenantAccessService();
    private final DispatchService service = new DispatchService(repository, mock(ReservationRepository.class),
            mock(EmergencyRequestRepository.class), mock(BloodUnitRepository.class),
            mock(InventoryMovementRepository.class), mock(EmergencyRequestService.class),
            mock(NotificationService.class), tenantAccess, mock(AuditService.class), mock(IdempotencyStore.class));

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test
    void listUsesSupplierTenantFiltersAndCapsPageSize() {
        AuthenticatedUser actor = new AuthenticatedUser(1L, "bank@example.test", "Bank Staff", Set.of(),
                Set.of(Permission.DISPATCH_READ), Set.of(10L, 20L),
                Set.of(new AuthenticatedUser.OrganizationRole(10L, "Bank", Role.BLOOD_BANK_ADMIN),
                        new AuthenticatedUser.OrganizationRole(20L, "Other", Role.DONOR)));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, actor.getAuthorities()));
        when(repository.findPageByOrganizations(any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(call -> Page.empty(call.getArgument(6)));

        var result = service.list(Dispatch.Status.PREPARING, 10L, 12L, 14L, " Nurse ",
                PageRequest.of(2, 150, Sort.by(Sort.Order.asc("status"))));

        ArgumentCaptor<java.util.Collection<Long>> orgs = ArgumentCaptor.forClass(java.util.Collection.class);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findPageByOrganizations(orgs.capture(), eq(Dispatch.Status.PREPARING), eq(10L),
                eq(12L), eq(14L), eq("Nurse"), page.capture());
        assertEquals(Set.of(10L), Set.copyOf(orgs.getValue()));
        assertEquals(100, page.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, page.getValue().getSort().getOrderFor("id").getDirection());
        assertEquals(100, result.size());
    }

    @Test
    void rejectsPageOffsetsOverOneHundredThousandBeforeRepositoryRead() {
        AuthenticatedUser actor = new AuthenticatedUser(2L, "admin@example.test", "Platform Admin",
                Set.of(Role.PLATFORM_ADMIN), Set.of(Permission.DISPATCH_READ), Set.of(), Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, actor.getAuthorities()));

        assertThrows(ValidationException.class, () -> service.list(null, null, null, null, null,
                PageRequest.of(1_001, 100)));
        verify(repository, never()).findPageUnscoped(any(), any(), any(), any(), any(), any());
    }
}
