package com.lifelink.analytics;

import com.lifelink.common.BloodGroup;
import com.lifelink.emergency.EmergencyRequest;
import com.lifelink.inventory.BloodUnit;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoAnalyticsReadRepository implements AnalyticsReadRepository {
    private final MongoTemplate mongo;

    public MongoAnalyticsReadRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override public long countExpiring(Long organizationId, Instant cutoff) {
        Criteria criteria = new Criteria().andOperator(
                organizationCriteria(organizationId),
                Criteria.where("expiresAt").lt(cutoff),
                Criteria.where("status").in(BloodUnit.Status.AVAILABLE.name(), BloodUnit.Status.RESERVED.name()));
        return mongo.count(Query.query(criteria), "blood_units");
    }

    @Override public List<Object[]> inventoryByBloodGroup(Long organizationId) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(new Criteria().andOperator(
                        organizationCriteria(organizationId),
                        Criteria.where("status").is(BloodUnit.Status.AVAILABLE.name()))),
                Aggregation.group("bloodGroup").count().as("count"));
        return mongo.aggregate(aggregation, "blood_units", Document.class).getMappedResults().stream()
                .map(row -> new Object[] {BloodGroup.valueOf(row.getString("_id")), number(row.get("count"))})
                .toList();
    }

    @Override public List<Object[]> requestsByStatus(Long organizationId) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(organizationCriteria(organizationId)),
                Aggregation.group("status").count().as("count"));
        AggregationResults<Document> results = mongo.aggregate(aggregation, "emergency_requests", Document.class);
        List<Object[]> grouped = new ArrayList<>();
        for (Document row : results.getMappedResults()) {
            grouped.add(new Object[] {EmergencyRequest.Status.valueOf(row.getString("_id")),
                    number(row.get("count"))});
        }
        return grouped;
    }

    private Criteria organizationCriteria(Long organizationId) {
        if (organizationId == null) return new Criteria();
        return new Criteria().orOperator(Criteria.where("organization.id").is(organizationId),
                Criteria.where("requestingOrganization.id").is(organizationId),
                Criteria.where("organizationId").is(organizationId),
                Criteria.where("requestingOrganizationId").is(organizationId));
    }

    private long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
