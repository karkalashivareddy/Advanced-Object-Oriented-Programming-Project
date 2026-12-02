package com.lifelink.analytics;

import java.time.Instant;
import java.util.List;

/** Database-side aggregate queries used by analytics; never materializes whole operational tables. */
public interface AnalyticsReadRepository {
    long countExpiring(Long organizationId, Instant cutoff);
    List<Object[]> inventoryByBloodGroup(Long organizationId);
    List<Object[]> requestsByStatus(Long organizationId);
}
