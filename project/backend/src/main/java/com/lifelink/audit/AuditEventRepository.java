package com.lifelink.audit;

import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AuditEventRepository {
    AuditEvent save(AuditEvent event);
    long count();
    Page<AuditEvent> search(Long organizationId, Long actorId, String action,
                            Instant from, Instant to, Pageable pageable);
}
