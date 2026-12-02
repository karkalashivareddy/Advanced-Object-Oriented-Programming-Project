package com.lifelink.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaOutboxEventDataRepository extends JpaRepository<OutboxEvent, Long> {
    Optional<OutboxEvent> findByEventId(String eventId);
    @Query("""
            select e from OutboxEvent e
            where e.status in (com.lifelink.notification.OutboxEvent$Status.PENDING,
                               com.lifelink.notification.OutboxEvent$Status.PROCESSING)
              and e.nextAttemptAt <= :now
            order by e.nextAttemptAt asc
            """)
    List<OutboxEvent> findDue(@Param("now") Instant now);
}
