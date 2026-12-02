package com.lifelink.emergency;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
class JpaRequestEventRepositoryAdapter implements RequestEventRepository {
    private final JpaRequestEventDataRepository repository;
    JpaRequestEventRepositoryAdapter(JpaRequestEventDataRepository repository) { this.repository = repository; }
    @Override public RequestEvent save(RequestEvent event) { return repository.save(event); }
    @Override public List<RequestEvent> findByRequestIdOrderByOccurredAtDesc(Long id) {
        return repository.findByRequestIdOrderByOccurredAtDesc(id);
    }
}
