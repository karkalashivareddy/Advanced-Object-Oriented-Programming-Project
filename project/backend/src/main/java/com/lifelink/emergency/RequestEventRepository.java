package com.lifelink.emergency;

import java.util.List;

public interface RequestEventRepository {
    RequestEvent save(RequestEvent event);
    List<RequestEvent> findByRequestIdOrderByOccurredAtDesc(Long requestId);
}
