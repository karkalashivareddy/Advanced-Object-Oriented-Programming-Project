package com.lifelink.emergency;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaRequestEventDataRepository extends JpaRepository<RequestEvent, Long> {
    List<RequestEvent> findByRequestIdOrderByOccurredAtDesc(Long requestId);
}
