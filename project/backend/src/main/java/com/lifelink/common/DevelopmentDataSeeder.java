package com.lifelink.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.audit.AuditService;
import com.lifelink.dispatch.Dispatch;
import com.lifelink.dispatch.DispatchRepository;
import com.lifelink.donor.Appointment;
import com.lifelink.donor.AppointmentRepository;
import com.lifelink.donor.Donation;
import com.lifelink.donor.DonorProfile;
import com.lifelink.donor.DonorProfileRepository;
import com.lifelink.donor.DonationRepository;
import com.lifelink.donor.ConsentRecord;
import com.lifelink.donor.ConsentRepository;
import com.lifelink.donor.ScreeningRecord;
import com.lifelink.donor.ScreeningRepository;
import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.emergency.EmergencyRequestRepository;
import com.lifelink.emergency.RequestEvent;
import com.lifelink.emergency.RequestEventRepository;
import com.lifelink.identity.OrganizationMembership;
import com.lifelink.identity.OrganizationMembershipRepository;
import com.lifelink.identity.Role;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.inventory.BloodUnit;
import com.lifelink.inventory.BloodUnitRepository;
import com.lifelink.inventory.InventoryMovement;
import com.lifelink.inventory.InventoryMovementRepository;
import com.lifelink.inventory.StorageLocation;
import com.lifelink.inventory.StorageLocationRepository;
import com.lifelink.notification.Notification;
import com.lifelink.notification.NotificationRepository;
import com.lifelink.notification.NotificationService;
import com.lifelink.notification.OutboxEvent;
import com.lifelink.notification.OutboxEventRepository;
import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import com.lifelink.reservation.Reservation;
import com.lifelink.reservation.ReservationRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"dev", "default", "postgres", "postgres-it", "mongodb"})
@ConditionalOnProperty(prefix = "lifelink.seed", name = "enabled", havingValue = "true")
public class DevelopmentDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevelopmentDataSeeder.class);

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final DonorProfileRepository donorRepository;
    private final ConsentRepository consentRepository;
    private final DonationRepository donationRepository;
    private final ScreeningRepository screeningRepository;
    private final BloodUnitRepository unitRepository;
    private final EmergencyRequestRepository requestRepository;
    private final RequestEventRepository eventRepository;
    private final NotificationRepository notificationRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AppointmentRepository appointmentRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final ReservationRepository reservationRepository;
    private final DispatchRepository dispatchRepository;
    private final InventoryMovementRepository movementRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final PasswordEncoder passwordEncoder;

    public DevelopmentDataSeeder(OrganizationRepository organizationRepository,
                                 UserRepository userRepository,
                                 OrganizationMembershipRepository membershipRepository,
                                 DonorProfileRepository donorRepository,
                                 ConsentRepository consentRepository,
                                 DonationRepository donationRepository,
                                 ScreeningRepository screeningRepository,
                                 BloodUnitRepository unitRepository,
                                 EmergencyRequestRepository requestRepository,
                                 RequestEventRepository eventRepository,
                                 NotificationRepository notificationRepository,
                                 AppointmentRepository appointmentRepository,
                                 StorageLocationRepository storageLocationRepository,
                                 ReservationRepository reservationRepository,
                                 DispatchRepository dispatchRepository,
                                 InventoryMovementRepository movementRepository,
                                 AuditService auditService,
                                 OutboxEventRepository outboxEventRepository,
                                 ObjectMapper objectMapper,
                                 PasswordEncoder passwordEncoder) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.donorRepository = donorRepository;
        this.consentRepository = consentRepository;
        this.donationRepository = donationRepository;
        this.screeningRepository = screeningRepository;
        this.unitRepository = unitRepository;
        this.requestRepository = requestRepository;
        this.eventRepository = eventRepository;
        this.notificationRepository = notificationRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.appointmentRepository = appointmentRepository;
        this.storageLocationRepository = storageLocationRepository;
        this.reservationRepository = reservationRepository;
        this.dispatchRepository = dispatchRepository;
        this.movementRepository = movementRepository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail("admin@lifelink.local")) {
            seedMissingOperationalData();
            log.info("Development seed data already present; missing operational demo records were reconciled");
            return;
        }
        Organization bank = organizationRepository.save(new Organization(
                "Central Blood Bank", Organization.Type.BLOOD_BANK, "BB-HYD-001",
                "Hyderabad", "Telangana", "bank@lifelink.local", "+914012345678", "Hyderabad metropolitan area"));
        bank.verify();
        organizationRepository.save(bank);
        Organization hospital = organizationRepository.save(new Organization(
                "LifeCare General Hospital", Organization.Type.HOSPITAL, "HOS-HYD-001",
                "Hyderabad", "Telangana", "hospital@lifelink.local", "+914012345679", "Hyderabad metropolitan area"));
        hospital.verify();
        organizationRepository.save(hospital);

        User admin = user("admin@lifelink.local", "Admin@123!", "Platform Administrator", Set.of(Role.PLATFORM_ADMIN));
        User bankAdmin = user("bank@lifelink.local", "Bank@123!", "Blood Bank Administrator",
                Set.of(Role.BLOOD_BANK_ADMIN));
        User inventory = user("inventory@lifelink.local", "Inventory@123!", "Inventory Manager",
                Set.of(Role.INVENTORY_MANAGER));
        User hospitalAdmin = user("hospital@lifelink.local", "Hospital@123!", "Hospital Administrator",
                Set.of(Role.HOSPITAL_ADMIN));
        User medical = user("medical@lifelink.local", "Medical@123!", "Medical Staff", Set.of(Role.MEDICAL_STAFF));
        User donorUser = user("donor@lifelink.local", "Donor@123!", "Demo Donor", Set.of(Role.DONOR));

        member(bankAdmin, bank, Role.BLOOD_BANK_ADMIN);
        member(inventory, bank, Role.INVENTORY_MANAGER);
        member(hospitalAdmin, hospital, Role.HOSPITAL_ADMIN);
        member(medical, hospital, Role.MEDICAL_STAFF);

        DonorProfile donor = donorRepository.save(new DonorProfile(donorUser,
                com.lifelink.common.BloodGroup.O_POSITIVE,
                java.time.LocalDate.of(1995, 5, 14), "12 Demo Street", "Hyderabad", "Telangana", "IN_APP"));
        // Synthetic city-centre demo point, not the real donor's home or the hospital address.
        GeoPoint demoOrigin = new GeoPoint(17.3850, 78.4867);
        donor.updateLocation(demoOrigin, Instant.now());
        consentRepository.save(new ConsentRecord(donor, "LOCATION_DISCOVERY", true));

        // Reproducible synthetic candidates: fictitious accounts, varied blood groups,
        // availability states and coordinates within a small demo area. These run only
        // when the development/demo seed property is explicitly enabled.
        BloodGroup[] groups = BloodGroup.values();
        for (int index = 0; index < 16; index++) {
            String email = "demo-donor-%02d@lifelink.local".formatted(index + 1);
            User candidateUser = user(email, "Donor@123!", "Synthetic Donor %02d".formatted(index + 1),
                    Set.of(Role.DONOR));
            DonorProfile candidate = new DonorProfile(candidateUser, groups[index % groups.length],
                    java.time.LocalDate.of(1990 + index % 10, 3, 12), null,
                    "Demo City", "Demo State", "IN_APP");
            int state = index % 6;
            if (state == 4) candidate.setAvailability(DonorProfile.Availability.TEMPORARILY_UNAVAILABLE);
            if (state == 5) candidate.setAvailability(DonorProfile.Availability.UNAVAILABLE);
            double latitude = 17.3850 + ((index % 4) - 1.5) * 0.018;
            double longitude = 78.4867 + ((index / 4) - 1.5) * 0.018;
            candidate.updateLocation(new GeoPoint(latitude, longitude), Instant.now());
            candidate = donorRepository.save(candidate);
            if (index % 2 == 0) {
                consentRepository.save(new ConsentRecord(candidate, "LOCATION_DISCOVERY", true));
            }
        }
        Donation donation = donationRepository.save(new Donation(donor, bank, null,
                Instant.now().minus(2, ChronoUnit.DAYS), "Demo donation"));
        donation.screen(true);
        donation.approve();
        donationRepository.save(donation);
        screeningRepository.save(new ScreeningRecord(donation, true, "Demo screening passed", bankAdmin));

        Instant collected = Instant.now().minus(2, ChronoUnit.DAYS);
        for (int index = 0; index < 6; index++) {
            BloodUnit unit = new BloodUnit("LL-WB-" + (1000 + index),
                    com.lifelink.common.BloodGroup.O_POSITIVE,
                    com.lifelink.common.ComponentType.WHOLE_BLOOD,
                    collected, collected.plus(35, ChronoUnit.DAYS), "COLD-ROOM-A", bank, donation);
            if (index < 4) {
                unit.release(Instant.now());
            }
            unitRepository.save(unit);
        }
        for (int index = 0; index < 3; index++) {
            BloodUnit unit = new BloodUnit("LL-RC-" + (2000 + index),
                    com.lifelink.common.BloodGroup.A_POSITIVE,
                    com.lifelink.common.ComponentType.RED_CELLS,
                    collected, collected.plus(42, ChronoUnit.DAYS), "COLD-ROOM-B", bank, null);
            unit.release(Instant.now());
            unitRepository.save(unit);
        }
        BloodUnit dedicatedDispatchUnit = new BloodUnit("LL-WB-1006",
                com.lifelink.common.BloodGroup.O_POSITIVE,
                com.lifelink.common.ComponentType.WHOLE_BLOOD,
                collected, collected.plus(35, ChronoUnit.DAYS), "COLD-ROOM-A", bank, null);
        dedicatedDispatchUnit.release(Instant.now());
        unitRepository.save(dedicatedDispatchUnit);

        EmergencyRequest request = new EmergencyRequest("LL-ER-DEMO-0001", hospital, "PATIENT-REF-001",
                com.lifelink.common.BloodGroup.O_POSITIVE, com.lifelink.common.ComponentType.WHOLE_BLOOD,
                2, EmergencyRequest.Priority.URGENT, Instant.now().plus(12, ChronoUnit.HOURS),
                "Demo emergency request; clinical details entered by authorized staff", hospitalAdmin.getId());
        request.verify(bankAdmin.getId());
        request.approve(bankAdmin.getId());
        requestRepository.save(request);
        eventRepository.save(new RequestEvent(request, "CREATED", "Seeded demo request", hospitalAdmin.getId()));
        eventRepository.save(new RequestEvent(request, "VERIFIED", "Verified by blood bank", bankAdmin.getId()));
        eventRepository.save(new RequestEvent(request, "APPROVED", "Approved for allocation review", bankAdmin.getId()));

        seedMissingOperationalData();

        notificationRepository.save(new Notification(bankAdmin, "Seed data ready",
                "Development demo data has been loaded", "SYSTEM", Notification.Channel.IN_APP));
        notificationRepository.save(new Notification(hospitalAdmin, "Request ready",
                "LL-ER-DEMO-0001 is awaiting allocation review", "REQUEST_CREATED", Notification.Channel.IN_APP));
        notificationRepository.save(new Notification(hospitalAdmin, "Delivery completed",
                "Synthetic request LL-ER-DEMO-0002 has been delivered", "DELIVERY_CONFIRMED",
                Notification.Channel.IN_APP));
        log.info("Development demo data created: 2 organizations, 22 users, 17 donors, 10 blood units, "
                + "2 requests, 1 appointment, 1 reservation, 1 dispatch");
    }

    private void seedMissingOperationalData() {
        Organization bank = organizationRepository.findByRegistrationCode("BB-HYD-001")
                .orElseThrow(() -> new IllegalStateException("Synthetic blood bank seed is missing"));
        Organization hospital = organizationRepository.findByRegistrationCode("HOS-HYD-001")
                .orElseThrow(() -> new IllegalStateException("Synthetic hospital seed is missing"));
        User donorUser = userRepository.findByEmail("donor@lifelink.local")
                .orElseThrow(() -> new IllegalStateException("Synthetic donor user is missing"));
        User bankAdmin = userRepository.findByEmail("bank@lifelink.local")
                .orElseThrow(() -> new IllegalStateException("Synthetic blood bank administrator is missing"));
        User hospitalAdmin = userRepository.findByEmail("hospital@lifelink.local")
                .orElseThrow(() -> new IllegalStateException("Synthetic hospital administrator is missing"));
        DonorProfile donor = donorRepository.findByUserId(donorUser.getId())
                .orElseThrow(() -> new IllegalStateException("Synthetic donor profile is missing"));

        List<StorageLocation> locations = storageLocationRepository.findByOrganizationId(bank.getId());
        if (locations.stream().noneMatch(location -> location.getCode().equals("COLD-ROOM-A"))) {
            storageLocationRepository.save(new StorageLocation(bank, "COLD-ROOM-A",
                    "Primary blood component refrigerator"));
        }
        if (locations.stream().noneMatch(location -> location.getCode().equals("COLD-ROOM-B"))) {
            storageLocationRepository.save(new StorageLocation(bank, "COLD-ROOM-B",
                    "Secondary blood component refrigerator"));
        }
        if (!appointmentRepository.existsByDonorIdAndOrganizationId(donor.getId(), bank.getId())) {
            Appointment appointment = new Appointment(donor, bank, Instant.now().plus(2, ChronoUnit.DAYS),
                    "Synthetic appointment for demo workflow");
            appointment.confirm();
            appointmentRepository.save(appointment);
        }
        List<BloodUnit> units = unitRepository.findAll();
        if (units.stream().noneMatch(unit -> unit.getUnitNumber().equals("LL-WB-1006"))) {
            Instant collected = Instant.now().minus(2, ChronoUnit.DAYS);
            BloodUnit dedicatedDispatchUnit = new BloodUnit("LL-WB-1006",
                    com.lifelink.common.BloodGroup.O_POSITIVE,
                    com.lifelink.common.ComponentType.WHOLE_BLOOD, collected,
                    collected.plus(35, ChronoUnit.DAYS), "COLD-ROOM-A", bank, null);
            dedicatedDispatchUnit.release(Instant.now());
            unitRepository.save(dedicatedDispatchUnit);
        }
        ensureDeliveryOutboxNotification(hospitalAdmin);
        if (dispatchRepository.findByIdempotencyKey("seed-dispatch-demo-0001").isPresent()) {
            return;
        }

        EmergencyRequest deliveredRequest = requestRepository.findAll().stream()
                .filter(candidate -> candidate.getRequestNumber().equals("LL-ER-DEMO-0002"))
                .findFirst().orElseGet(() -> {
                    EmergencyRequest created = new EmergencyRequest("LL-ER-DEMO-0002", hospital,
                            "PATIENT-REF-002", com.lifelink.common.BloodGroup.O_POSITIVE,
                            com.lifelink.common.ComponentType.WHOLE_BLOOD, 1,
                            EmergencyRequest.Priority.CRITICAL, Instant.now().plus(6, ChronoUnit.HOURS),
                            "Synthetic emergency request with a completed delivery", hospitalAdmin.getId());
                    created.verify(bankAdmin.getId());
                    created.approve(bankAdmin.getId());
                    created.markAllocating();
                    requestRepository.save(created);
                    eventRepository.save(new RequestEvent(created, "CREATED", "Seeded synthetic demo request",
                            hospitalAdmin.getId()));
                    eventRepository.save(new RequestEvent(created, "APPROVED", "Approved for allocation",
                            bankAdmin.getId()));
                    return created;
                });
        BloodUnit dispatchUnit = unitRepository.findAll().stream()
                .filter(unit -> unit.getUnitNumber().equals("LL-WB-1006")
                        && unit.getStatus() == BloodUnit.Status.AVAILABLE
                        && unit.getOrganization().getId().equals(bank.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No synthetic available unit for demo delivery"));

        Reservation reservation = new Reservation(dispatchUnit, deliveredRequest, hospital,
                Instant.now().plus(30, ChronoUnit.MINUTES), "seed-reservation-demo-0001");
        reservationRepository.save(reservation);
        Instant reservedAt = Instant.now();
        if (!unitRepository.reserveIfAvailable(dispatchUnit, reservation.getId(), reservedAt)) {
            throw new IllegalStateException("Could not reserve the synthetic demo blood unit");
        }
        reservationRepository.markActiveUnit(reservation.getId());
        movementRepository.save(new InventoryMovement(dispatchUnit, BloodUnit.Status.AVAILABLE.name(),
                BloodUnit.Status.RESERVED.name(), "Synthetic demo request reservation", null));
        eventRepository.save(new RequestEvent(deliveredRequest, "RESERVED", "Synthetic unit reserved",
                hospitalAdmin.getId()));

        reservationRepository.clearActiveUnit(reservation);
        reservation.confirm(Instant.now());
        reservationRepository.save(reservation);
        Dispatch dispatch = new Dispatch(reservation, deliveredRequest, bank, "Synthetic courier",
                "seed-dispatch-demo-0001");
        dispatchRepository.save(dispatch);
        dispatchUnit.dispatch();
        dispatchUnit.clearReservation();
        unitRepository.save(dispatchUnit);
        movementRepository.save(new InventoryMovement(dispatchUnit, BloodUnit.Status.RESERVED.name(),
                BloodUnit.Status.DISPATCHED.name(), "Synthetic demo dispatch", null));
        deliveredRequest.markReserved();
        deliveredRequest.markInTransit();
        dispatch.depart();
        dispatchRepository.save(dispatch);
        requestRepository.save(deliveredRequest);
        eventRepository.save(new RequestEvent(deliveredRequest, "DISPATCHED", "Synthetic delivery in transit",
                bankAdmin.getId()));
        dispatch.deliver("Synthetic recipient");
        dispatchRepository.save(dispatch);
        String dispatchedStatus = dispatchUnit.getStatus().name();
        dispatchUnit.deliver();
        unitRepository.save(dispatchUnit);
        movementRepository.save(new InventoryMovement(dispatchUnit, dispatchedStatus,
                BloodUnit.Status.DELIVERED.name(), "Synthetic demo delivery confirmed", null));
        deliveredRequest.fulfil();
        requestRepository.save(deliveredRequest);
        eventRepository.save(new RequestEvent(deliveredRequest, "FULFILLED", "Synthetic delivery completed",
                hospitalAdmin.getId()));
        auditService.record("DEMO_DELIVERY", "REQUEST", deliveredRequest.getRequestNumber(),
                hospital.getId(), "SUCCESS", java.util.Map.of("synthetic", "true"));
    }

    private void ensureDeliveryOutboxNotification(User recipient) {
        String eventId = "seed-delivery-notification-v1";
        if (outboxEventRepository.findByEventId(eventId).isPresent()) {
            return;
        }
        String title = "Synthetic delivery event";
        String body = "The demo request delivery was recorded in the MongoDB outbox.";
        String type = "DEMO_DELIVERY";
        Notification notification = notificationRepository.save(new Notification(recipient, title, body, type,
                Notification.Channel.IN_APP));
        String payload;
        try {
            payload = objectMapper.writeValueAsString(new NotificationService.NotificationPayload(
                    recipient.getId(), notification.getPublicId(), title, body, type));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize synthetic notification outbox event", ex);
        }
        outboxEventRepository.save(new OutboxEvent(eventId, "notification.created", payload));
    }

    private User user(String email, String password, String fullName, Set<Role> roles) {
        return userRepository.save(new User(email, passwordEncoder.encode(password), fullName,
                "+910000000000", User.Status.ACTIVE, roles));
    }

    private void member(User user, Organization organization, Role role) {
        membershipRepository.save(new OrganizationMembership(user, organization, role));
    }
}
