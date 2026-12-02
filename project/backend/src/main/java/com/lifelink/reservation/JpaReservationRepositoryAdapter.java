package com.lifelink.reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaReservationRepositoryAdapter implements ReservationRepository {
    private final JpaReservationDataRepository repository;
    JpaReservationRepositoryAdapter(JpaReservationDataRepository repository) { this.repository = repository; }
    @Override public Optional<Reservation> findById(Long id) { return repository.findById(id); }
    @Override public List<Reservation> findAll() { return repository.findAll(); }
    @Override public Reservation save(Reservation value) { return repository.save(value); }
    @Override public Reservation saveAndFlush(Reservation value) { return repository.saveAndFlush(value); }
    @Override public Optional<Reservation> findByIdempotencyKey(String key) { return repository.findByIdempotencyKey(key); }
    @Override public List<Reservation> findExpired(Instant now) { return repository.findExpired(now); }
    @Override public List<Reservation> findByRequestId(Long id) { return repository.findByRequestId(id); }
    @Override public long countByStatus(Reservation.Status status) { return repository.countByStatus(status); }
    @Override public long countByOrganizationIdAndStatus(Long id, Reservation.Status status) {
        return repository.countByOrganizationIdAndStatus(id, status);
    }
    @Override public void markActiveUnit(Long id) { repository.markActiveUnit(id); }
    @Override public void clearActiveUnit(Long id) { repository.clearActiveUnit(id); }
}
