package com.lifelink.donor;

import com.lifelink.audit.AuditService;
import com.lifelink.common.exception.BusinessRuleViolationException;
import com.lifelink.common.exception.ResourceNotFoundException;
import com.lifelink.common.exception.TenantAccessDeniedException;
import com.lifelink.common.GeoPoint;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.common.PageResponse;
import com.lifelink.donor.dto.DonorDtos.AppointmentActionRequest;
import com.lifelink.donor.dto.DonorDtos.AppointmentRequest;
import com.lifelink.donor.dto.DonorDtos.AppointmentView;
import com.lifelink.donor.dto.DonorDtos.ConsentRequest;
import com.lifelink.donor.dto.DonorDtos.ConsentView;
import com.lifelink.donor.dto.DonorDtos.CreateProfileRequest;
import com.lifelink.donor.dto.DonorDtos.ProfileView;
import com.lifelink.donor.dto.DonorDtos.UpdateProfileRequest;
import com.lifelink.donor.dto.DonorDtos.LocationPreferenceRequest;
import com.lifelink.donor.dto.DonorDtos.LocationPreferenceView;
import com.lifelink.identity.AuthenticatedUser;
import com.lifelink.identity.OrganizationMembershipRepository;
import com.lifelink.identity.Permission;
import com.lifelink.identity.TenantAccessService;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonorService {
    private final DonorProfileRepository donorRepository;
    private final ConsentRepository consentRepository;
    private final AppointmentRepository appointmentRepository;
    private final DonationRepository donationRepository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final TenantAccessService tenantAccess;
    private final AuditService auditService;

    public DonorService(DonorProfileRepository donorRepository, ConsentRepository consentRepository,
                        AppointmentRepository appointmentRepository, DonationRepository donationRepository,
                        UserRepository userRepository, OrganizationRepository organizationRepository,
                        OrganizationMembershipRepository membershipRepository,
                        TenantAccessService tenantAccess, AuditService auditService) {
        this.donorRepository = donorRepository;
        this.consentRepository = consentRepository;
        this.appointmentRepository = appointmentRepository;
        this.donationRepository = donationRepository;
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.tenantAccess = tenantAccess;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProfileView> list(String search, com.lifelink.common.BloodGroup bloodGroup,
                                          DonorProfile.Availability availability,
                                          String city, String state, Pageable pageable) {
        AuthenticatedUser user = tenantAccess.currentUser();
        tenantAccess.requirePermission(Permission.DONOR_READ);
        String normalizedSearch = normalizeFilter(search);
        String normalizedCity = normalizeFilter(city);
        String normalizedState = normalizeFilter(state);
        Page<DonorProfile> page;
        if (user.isPlatformAdmin()) {
            page = donorRepository.searchAll(bloodGroup, availability, normalizedCity, normalizedState,
                    normalizedSearch, pageable);
        } else {
            Set<Long> visibleOrganizations = user.organizationIds().stream()
                    .filter(id -> user.hasPermissionForOrganization(Permission.DONOR_READ, id))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            page = visibleOrganizations.isEmpty()
                    ? donorRepository.searchOwned(user.userId(), bloodGroup, availability, normalizedCity, normalizedState,
                            normalizedSearch, pageable)
                    : donorRepository.findVisibleToUser(user.userId(), visibleOrganizations, bloodGroup, availability,
                            normalizedCity, normalizedState, normalizedSearch, pageable);
        }
        return PageResponse.from(page, ProfileView::of);
    }

    private String normalizeFilter(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Transactional(readOnly = true)
    public ProfileView get(Long id) {
        DonorProfile profile = find(id);
        requireDonorAccess(profile, Permission.DONOR_READ);
        return ProfileView.of(profile);
    }

    @Transactional
    public ProfileView create(CreateProfileRequest request) {
        AuthenticatedUser current = tenantAccess.currentUser();
        Long targetUserId = request.userId() == null ? current.userId() : request.userId();
        if (!targetUserId.equals(current.userId())) {
            tenantAccess.requirePermission(Permission.DONOR_MANAGE);
        }
        if (donorRepository.findByUserId(targetUserId).isPresent()) {
            throw new BusinessRuleViolationException("A donor profile already exists for this user");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", targetUserId));
        DonorProfile profile = new DonorProfile(user, request.bloodGroup(), request.dateOfBirth(),
                request.address(), request.city(), request.state(), request.preferredContact());
        donorRepository.save(profile);
        auditService.record("DONOR_PROFILE_CREATE", "DONOR", profile.getPublicId(), null, "SUCCESS", Map.of());
        return ProfileView.of(profile);
    }

    @Transactional
    public ProfileView update(Long id, UpdateProfileRequest request) {
        DonorProfile profile = find(id);
        requireDonorAccess(profile, Permission.DONOR_MANAGE);
        profile.updateContact(request.address(), request.city(), request.state(), request.preferredContact());
        if (request.availability() != null) {
            profile.setAvailability(request.availability());
        }
        donorRepository.save(profile);
        auditService.record("DONOR_PROFILE_UPDATE", "DONOR", profile.getPublicId(), null, "SUCCESS", Map.of());
        return ProfileView.of(profile);
    }

    @Transactional
    public ConsentView addConsent(Long donorId, ConsentRequest request) {
        DonorProfile profile = find(donorId);
        requireDonorAccess(profile, Permission.DONOR_MANAGE);
        if (request.type() != null && "LOCATION_DISCOVERY".equalsIgnoreCase(request.type().trim())) {
            throw new BusinessRuleViolationException("Use the location preference workflow for location consent");
        }
        ConsentRecord consent = new ConsentRecord(profile, request.type(), request.granted());
        consentRepository.save(consent);
        auditService.record("CONSENT_RECORD", "DONOR", profile.getPublicId(), null, "SUCCESS",
                Map.of("type", request.type()));
        return ConsentView.of(consent);
    }

    @Transactional(readOnly = true)
    public List<ConsentView> consents(Long donorId) {
        requireDonorAccess(find(donorId), Permission.DONOR_READ);
        return consentRepository.findByDonorId(donorId).stream().map(ConsentView::of).toList();
    }

    @Transactional
    public void withdrawConsent(Long donorId, Long consentId) {
        DonorProfile profile = find(donorId);
        ConsentRecord consent = consentRepository.findById(consentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consent", consentId));
        if (!consent.getDonor().getId().equals(donorId)) {
            throw new ResourceNotFoundException("Consent", consentId);
        }
        if ("LOCATION_DISCOVERY".equalsIgnoreCase(consent.getType())) {
            requireDonorOwner(profile);
            profile.clearLocation();
        } else {
            requireDonorAccess(profile, Permission.DONOR_MANAGE);
        }
        consent.withdraw(Instant.now());
        consentRepository.save(consent);
        donorRepository.save(profile);
        auditService.record("CONSENT_WITHDRAW", "DONOR", profile.getPublicId(), null, "SUCCESS", Map.of());
    }

    /**
     * Updates explicit opt-in and coordinates atomically. Only the donor can grant or
     * revoke this consent; revocation clears the stored point in the same transaction.
     */
    @Transactional
    public LocationPreferenceView updateLocationPreference(Long donorId, LocationPreferenceRequest request) {
        DonorProfile profile = find(donorId);
        requireDonorOwner(profile);
        Instant now = Instant.now();
        boolean enabled = Boolean.TRUE.equals(request.enabled());
        if (enabled) {
            GeoPoint point;
            try {
                point = new GeoPoint(request.latitude(), request.longitude());
            } catch (IllegalArgumentException invalidPoint) {
                throw new ValidationException(invalidPoint.getMessage());
            }
            if (!consentRepository.existsByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(
                    donorId, "LOCATION_DISCOVERY")) {
                consentRepository.save(new ConsentRecord(profile, "LOCATION_DISCOVERY", true));
            }
            profile.updateLocation(point, now);
        } else {
            consentRepository.findByDonorIdAndTypeAndGrantedTrueAndWithdrawnAtIsNull(
                    donorId, "LOCATION_DISCOVERY").forEach(consent -> {
                        consent.withdraw(now);
                        consentRepository.save(consent);
                    });
            profile.clearLocation();
        }
        donorRepository.save(profile);
        auditService.record("DONOR_LOCATION_CONSENT_" + (enabled ? "GRANT" : "WITHDRAW"),
                "DONOR", profile.getPublicId(), null, "SUCCESS", Map.of("enabled", Boolean.toString(enabled)));
        return new LocationPreferenceView(enabled, enabled ? profile.getLocationUpdatedAt() : null);
    }

    @Transactional
    public AppointmentView requestAppointment(Long donorId, AppointmentRequest request) {
        DonorProfile profile = find(donorId);
        AuthenticatedUser current = tenantAccess.currentUser();
        if (!profile.getUser().getId().equals(current.userId())) {
            tenantAccess.requirePermission(Permission.APPOINTMENT_MANAGE);
        }
        boolean donorSelfBooking = profile.getUser().getId().equals(current.userId());
        Long organizationId = donorSelfBooking && request.organizationId() != null
                ? request.organizationId()
                : tenantAccess.requireActiveOrganization(request.organizationId());
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization", organizationId));
        if (donorSelfBooking && (organization.getType() != Organization.Type.BLOOD_BANK || !organization.isVerified())) {
            throw new BusinessRuleViolationException("Appointments require a verified blood bank");
        }
        if (donorSelfBooking && !membershipRepository.existsByUserIdAndOrganizationId(
                profile.getUser().getId(), organizationId)
                && !donationRepository.existsByDonorIdAndOrganizationId(profile.getId(), organizationId)) {
            throw new TenantAccessDeniedException(organizationId);
        }
        if (!donorSelfBooking) {
            tenantAccess.requireOrganizationAndPermission(organizationId, Permission.APPOINTMENT_MANAGE);
        }
        Appointment appointment = new Appointment(profile, organization, request.scheduledAt(), request.notes());
        appointmentRepository.save(appointment);
        auditService.record("APPOINTMENT_REQUEST", "APPOINTMENT", appointment.getPublicId(),
                organizationId, "SUCCESS", Map.of());
        return AppointmentView.of(appointment);
    }

    @Transactional
    public AppointmentView actionAppointment(Long appointmentId, AppointmentActionRequest request) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", appointmentId));
        tenantAccess.requireOrganizationAndPermission(appointment.getOrganization().getId(),
                Permission.APPOINTMENT_MANAGE);
        switch (request.action() == null ? "" : request.action().toUpperCase()) {
            case "CONFIRM" -> appointment.confirm();
            case "COMPLETE" -> appointment.complete();
            case "CANCEL" -> appointment.cancel();
            case "REJECT" -> appointment.reject();
            default -> throw new BusinessRuleViolationException("Unknown appointment action");
        }
        appointmentRepository.save(appointment);
        auditService.record("APPOINTMENT_" + request.action().toUpperCase(), "APPOINTMENT",
                appointment.getPublicId(), appointment.getOrganization().getId(), "SUCCESS", Map.of());
        return AppointmentView.of(appointment);
    }

    @Transactional(readOnly = true)
    public List<AppointmentView> appointments(Long donorId) {
        requireDonorAccess(find(donorId), Permission.DONOR_READ);
        return appointmentRepository.findByDonorIdOrderByScheduledAtDesc(donorId)
                .stream().map(AppointmentView::of).toList();
    }

    /** Owner access is allowed for a donor's own records; staff access must be scoped to an organization that owns a donation for that donor. */
    private void requireDonorAccess(DonorProfile profile, Permission permission) {
        AuthenticatedUser user = tenantAccess.currentUser();
        if (user.isPlatformAdmin() || profile.getUser().getId().equals(user.userId())) {
            return;
        }
        boolean allowed = donationRepository.findByDonorIdOrderByDonatedAtDesc(profile.getId()).stream()
                .anyMatch(donation -> user.belongsTo(donation.getOrganization().getId())
                        && user.hasPermissionForOrganization(permission, donation.getOrganization().getId()));
        if (!allowed) {
            throw new TenantAccessDeniedException(profile.getId());
        }
    }

    private void requireDonorOwner(DonorProfile profile) {
        if (!profile.getUser().getId().equals(tenantAccess.currentUser().userId())) {
            throw new TenantAccessDeniedException(profile.getId());
        }
    }

    private DonorProfile find(Long id) {
        return donorRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("DonorProfile", id));
    }
}
