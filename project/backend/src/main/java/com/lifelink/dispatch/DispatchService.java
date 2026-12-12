package com.lifelink.dispatch;

import com.lifelink.audit.AuditService;
import com.lifelink.common.exception.BusinessRuleViolationException;
import com.lifelink.common.exception.ResourceNotFoundException;
import com.lifelink.common.exception.UnauthorizedOperationException;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.common.PageResponse;
import com.lifelink.dispatch.dto.DispatchDtos.CreateRequest;
import com.lifelink.dispatch.dto.DispatchDtos.DeliveryRequest;
import com.lifelink.dispatch.dto.DispatchDtos.IncidentRequest;
import com.lifelink.dispatch.dto.DispatchDtos.View;
import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.emergency.EmergencyRequestService;
import com.lifelink.identity.AuthenticatedUser;
import com.lifelink.identity.Permission;
import com.lifelink.identity.Role;
import com.lifelink.identity.TenantAccessService;
import com.lifelink.inventory.BloodUnit;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.inventory.InventoryMovement;
import com.lifelink.inventory.InventoryMovementRepository;
import com.lifelink.notification.NotificationService;
import com.lifelink.organization.Organization;
import com.lifelink.reservation.Reservation;
import com.lifelink.reservation.ReservationRepository;
import com.lifelink.reservation.IdempotencyStore;
import com.lifelink.reservation.ReservationService.Idempotency;
import java.time.Instant;
import java.util.List;
import java.util.Collection;
import java.util.ArrayList;
import java.util.Set;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispatchService {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long MAX_OFFSET = 100_000;
    private static final int MAX_SEARCH_LENGTH = 100;
    private static final Set<String> ALLOWED_LIST_SORTS = Set.of("id", "status", "dispatchedAt", "deliveredAt");
    private final DispatchRepository repository;
    private final ReservationRepository reservationRepository;
    private final EmergencyRequestRepository requestRepository;
    private final BloodUnitRepository unitRepository;
    private final InventoryMovementRepository movementRepository;
    private final EmergencyRequestService requestService;
    private final NotificationService notificationService;
    private final TenantAccessService tenantAccess;
    private final AuditService auditService;
    private final IdempotencyStore idempotency;

    public DispatchService(DispatchRepository repository, ReservationRepository reservationRepository,
                           EmergencyRequestRepository requestRepository, BloodUnitRepository unitRepository,
                           InventoryMovementRepository movementRepository,
                           EmergencyRequestService requestService, NotificationService notificationService,
                           TenantAccessService tenantAccess, AuditService auditService,
                           IdempotencyStore idempotency) {
        this.repository = repository;
        this.reservationRepository = reservationRepository;
        this.requestRepository = requestRepository;
        this.unitRepository = unitRepository;
        this.movementRepository = movementRepository;
        this.requestService = requestService;
        this.notificationService = notificationService;
        this.tenantAccess = tenantAccess;
        this.auditService = auditService;
        this.idempotency = idempotency;
    }

    @Transactional(readOnly = true)
    public PageResponse<View> list(Dispatch.Status status, Long organizationId, Long reservationId, Long requestId,
                                   String search, Pageable requested) {
        tenantAccess.requirePermission(Permission.DISPATCH_READ);
        AuthenticatedUser user = tenantAccess.currentUser();
        Pageable pageable = boundedPageable(requested);
        String normalizedSearch = normalizeSearch(search);
        Page<Dispatch> page;
        if (user.isPlatformAdmin()) {
            page = repository.findPageUnscoped(status, organizationId, reservationId, requestId,
                    normalizedSearch, pageable);
        } else {
            Collection<Long> readableOrganizations = user.organizationIds().stream()
                    .filter(id -> user.hasPermissionForOrganization(Permission.DISPATCH_READ, id)).toList();
            if (readableOrganizations.isEmpty()) return PageResponse.from(Page.empty(pageable), View::of);
            page = repository.findPageByOrganizations(readableOrganizations, status, organizationId,
                    reservationId, requestId, normalizedSearch, pageable);
        }
        return PageResponse.from(page, View::of);
    }

    private Pageable boundedPageable(Pageable requested) {
        int number = requested == null || requested.isUnpaged() ? 0 : requested.getPageNumber();
        int size = requested == null || requested.isUnpaged() ? DEFAULT_PAGE_SIZE
                : Math.max(1, Math.min(requested.getPageSize(), MAX_PAGE_SIZE));
        if ((long) number * size > MAX_OFFSET) {
            throw new ValidationException("Dispatch listing page is too far from the start",
                    java.util.Map.of("page", "must resolve to an offset of " + MAX_OFFSET + " or less"));
        }
        List<Sort.Order> orders = new ArrayList<>();
        if (requested != null && requested.isPaged()) requested.getSort().forEach(order -> {
            if (!ALLOWED_LIST_SORTS.contains(order.getProperty())) {
                throw new ValidationException("Unsupported dispatch sort field",
                        java.util.Map.of("sort", "must be one of id, status, dispatchedAt, deliveredAt"));
            }
            orders.add(order);
        });
        if (orders.isEmpty()) orders.add(Sort.Order.desc("dispatchedAt"));
        if (orders.stream().noneMatch(order -> order.getProperty().equals("id"))) orders.add(Sort.Order.desc("id"));
        return PageRequest.of(number, size, Sort.by(orders));
    }

    private String normalizeSearch(String search) {
        if (search == null || search.isBlank()) return null;
        String value = search.trim();
        if (value.length() > MAX_SEARCH_LENGTH) {
            throw new ValidationException("Dispatch search is too long",
                    java.util.Map.of("search", "must be at most " + MAX_SEARCH_LENGTH + " characters"));
        }
        return value;
    }

    @Transactional(readOnly = true)
    public View get(Long id) {
        Dispatch dispatch = find(id);
        tenantAccess.requireOrganizationAndPermission(dispatch.getOrganization().getId(),
                Permission.DISPATCH_READ);
        return View.of(dispatch);
    }

    @Transactional
    public View create(CreateRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BusinessRuleViolationException("Idempotency-Key header is required");
        }
        String key = idempotencyKey.trim();
        Reservation reservation = reservationRepository.findById(request.reservationId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", request.reservationId()));
        // Lock in request -> unit order, the same order used by request expiry and
        // allocation confirm, so a TTL expiry cannot deadlock against dispatch.
        EmergencyRequest emergencyRequest = requestRepository.findByIdForUpdate(reservation.getRequest().getId())
                .orElseThrow(() -> new ResourceNotFoundException("EmergencyRequest", reservation.getRequest().getId()));
        // Lock the supplied unit before the idempotency claim so same-key replays and
        // competing reservations for the same unit serialize on a single row.
        BloodUnit unit = unitRepository.findByIdForUpdate(reservation.getBloodUnit().getId())
                .orElseThrow(() -> new ResourceNotFoundException("BloodUnit", reservation.getBloodUnit().getId()));
        Organization requestingOrganization = reservation.getOrganization();
        Organization supplyingOrganization = unit.getOrganization();
        requireDispatchCreatePermission(requestingOrganization, supplyingOrganization);
        // The replayed View contains assignedStaff, so it is part of the request
        // identity: the same key with different staff must be a fingerprint conflict.
        String hash = Idempotency.fingerprint(String.valueOf(request.reservationId()),
                request.assignedStaff().trim());
        // State validation is part of the work, not a precondition: a COMPLETED replay
        // must return its stored View even if the reservation TTL has since elapsed.
        return idempotency.execute(Idempotency.DISPATCH_CREATE, key, hash, View.class, () -> {
            if (reservation.getStatus() != Reservation.Status.CONFIRMED) {
                throw new BusinessRuleViolationException("Only confirmed reservations can be dispatched");
            }
            if (!reservation.getExpiresAt().isAfter(Instant.now())) {
                throw new BusinessRuleViolationException("Confirmed reservation has expired");
            }
            if (repository.existsByReservationId(reservation.getId())) {
                throw new BusinessRuleViolationException("A dispatch already exists for this reservation");
            }
            Dispatch dispatch = new Dispatch(reservation, emergencyRequest, supplyingOrganization,
                    request.assignedStaff(), key);
            repository.saveAndFlush(dispatch);
            unit.dispatch();
            // The unit is no longer reserved once dispatch owns it; keep the
            // status/pointer invariant enforced by V4 before the transaction commits.
            unit.clearReservation();
            unitRepository.save(unit);
            movementRepository.save(new InventoryMovement(unit, BloodUnit.Status.RESERVED.name(),
                    BloodUnit.Status.DISPATCHED.name(), "Dispatch created", null));
            requestService.markState(emergencyRequest.getId(), EmergencyRequest.Status.IN_TRANSIT, "DISPATCH_CREATED");
            auditService.record("DISPATCH_CREATE", "DISPATCH", dispatch.getPublicId(),
                    supplyingOrganization.getId(), "SUCCESS", Map.of("unit", unit.getUnitNumber()));
            return View.of(dispatch);
        });
    }

    /**
     * Dispatch is a blood-bank action: authorization must be checked against the
     * organization that supplied the unit, not the hospital that requested it.
     * Hospital membership never grants DISPATCH_CREATE. Users outside both tenants
     * still receive the original tenant-denial response.
     */
    private void requireDispatchCreatePermission(Organization requestingOrganization,
                                                 Organization supplyingOrganization) {
        AuthenticatedUser user = tenantAccess.currentUser();
        if (user.isPlatformAdmin()) {
            tenantAccess.requirePermission(Permission.DISPATCH_CREATE);
            return;
        }
        Long supplierOrgId = supplyingOrganization.getId();
        boolean bankStaffAtSupplier = supplyingOrganization.getType() == Organization.Type.BLOOD_BANK
                && user.belongsTo(supplierOrgId)
                && user.hasPermissionForOrganization(Permission.DISPATCH_CREATE, supplierOrgId)
                && user.memberships().stream()
                        .anyMatch(member -> supplierOrgId.equals(member.organizationId())
                                && (member.role() == Role.BLOOD_BANK_ADMIN
                                || member.role() == Role.INVENTORY_MANAGER));
        if (bankStaffAtSupplier) {
            return;
        }
        tenantAccess.requireOrganizationAndPermission(requestingOrganization.getId(), Permission.DISPATCH_CREATE);
        throw new UnauthorizedOperationException(
                "Dispatch creation requires blood-bank staff access to the supplying organization");
    }

    @Transactional
    public View depart(Long id) {
        Dispatch dispatch = find(id);
        tenantAccess.requireOrganizationAndPermission(dispatch.getOrganization().getId(),
                Permission.DISPATCH_MANAGE);
        dispatch.depart();
        repository.save(dispatch);
        auditService.record("DISPATCH_DEPART", "DISPATCH", dispatch.getPublicId(),
                dispatch.getOrganization().getId(), "SUCCESS", Map.of());
        return View.of(dispatch);
    }

    @Transactional
    public View deliver(Long id, DeliveryRequest request) {
        Dispatch dispatch = find(id);
        tenantAccess.requireOrganizationAndPermission(dispatch.getOrganization().getId(),
                Permission.DISPATCH_MANAGE);
        // Match Dispatch.deliver(), which explicitly allows recovery and delivery
        // after an INCIDENT has been reported. Only truly terminal/early states are
        // rejected here; the aggregate remains the single transition authority.
        if (dispatch.getStatus() != Dispatch.Status.IN_TRANSIT
                && dispatch.getStatus() != Dispatch.Status.INCIDENT) {
            throw new BusinessRuleViolationException("Dispatch must be in transit or have an open incident before delivery");
        }
        dispatch.deliver(request.recipientName());
        repository.save(dispatch);
        // Keep the same request -> unit lock order as create/expiry before writing
        // the terminal request state while the unit row is locked.
        EmergencyRequest emergencyRequest = requestRepository.findByIdForUpdate(dispatch.getRequest().getId())
                .orElseThrow(() -> new ResourceNotFoundException("EmergencyRequest", dispatch.getRequest().getId()));
        BloodUnit unit = unitRepository.findByIdForUpdate(dispatch.getReservation().getBloodUnit().getId())
                .orElseThrow(() -> new ResourceNotFoundException("BloodUnit", dispatch.getReservation().getBloodUnit().getId()));
        unit.deliver();
        unitRepository.save(unit);
        movementRepository.save(new InventoryMovement(unit, BloodUnit.Status.DISPATCHED.name(),
                BloodUnit.Status.DELIVERED.name(), "Delivery confirmed", null));
        requestService.markState(emergencyRequest.getId(), EmergencyRequest.Status.FULFILLED, "DELIVERY_CONFIRMED");
        notificationService.notifyOrganizationAdmins(dispatch.getOrganization().getId(), "Delivery confirmed",
                dispatch.getRequest().getRequestNumber() + " was delivered", "DELIVERY_CONFIRMED");
        auditService.record("DISPATCH_DELIVER", "DISPATCH", dispatch.getPublicId(),
                dispatch.getOrganization().getId(), "SUCCESS", Map.of());
        return View.of(dispatch);
    }

    @Transactional
    public View incident(Long id, IncidentRequest request) {
        Dispatch dispatch = find(id);
        tenantAccess.requireOrganizationAndPermission(dispatch.getOrganization().getId(),
                Permission.DISPATCH_MANAGE);
        dispatch.reportIncident(request.description());
        repository.save(dispatch);
        auditService.record("DISPATCH_INCIDENT", "DISPATCH", dispatch.getPublicId(),
                dispatch.getOrganization().getId(), "FAILURE", Map.of("reason", request.description()));
        return View.of(dispatch);
    }

    private Dispatch find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Dispatch", id));
    }
}
