package com.lifelink.donor;

import com.lifelink.organization.Organization;
import com.lifelink.organization.OrganizationRepository;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoAppointmentRepositoryAdapter implements AppointmentRepository {
    private final MongoAppointmentDataRepository repository;
    private final DonorProfileRepository donors;
    private final OrganizationRepository organizations;
    private final MongoSequenceGenerator sequences;

    public MongoAppointmentRepositoryAdapter(MongoAppointmentDataRepository repository,
            DonorProfileRepository donors, OrganizationRepository organizations, MongoSequenceGenerator sequences) {
        this.repository = repository;
        this.donors = donors;
        this.organizations = organizations;
        this.sequences = sequences;
    }

    @Override public Optional<Appointment> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override public Appointment save(Appointment appointment) {
        boolean isNew = appointment.getId() == null;
        if (isNew) appointment.assignMongoGeneratedId(sequences.next(Appointment.class.getName()));
        appointment.prepareMongoPersistence(Instant.now());
        AppointmentDocument saved = repository.save(AppointmentDocument.fromDomain(appointment, isNew));
        saved.updateMetadataFrom(appointment);
        return appointment;
    }

    @Override public List<Appointment> findByDonorIdOrderByScheduledAtDesc(Long donorId) {
        return repository.findByDonorIdOrderByScheduledAtDesc(donorId).stream().map(this::toDomain).toList();
    }

    @Override public List<Appointment> findByOrganizationIdOrderByScheduledAtDesc(Long organizationId) {
        return repository.findByOrganizationIdOrderByScheduledAtDesc(organizationId).stream()
                .map(this::toDomain).toList();
    }

    @Override public boolean existsByDonorIdAndOrganizationId(Long donorId, Long organizationId) {
        return repository.existsByDonorIdAndOrganizationId(donorId, organizationId);
    }

    private Appointment toDomain(AppointmentDocument document) {
        DonorProfile donor = donors.findById(document.getDonorId())
                .orElseThrow(() -> new IllegalStateException("Appointment references a missing donor"));
        Organization organization = organizations.findById(document.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Appointment references a missing organization"));
        return document.toDomain(donor, organization);
    }
}
