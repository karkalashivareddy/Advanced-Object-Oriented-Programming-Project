package com.lifelink.identity;

import java.util.Optional;
import java.time.Instant;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoUserRepositoryAdapter implements UserRepository {
    private final MongoUserDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator;

    public MongoUserRepositoryAdapter(MongoUserDataRepository repository, MongoTemplate mongoTemplate,
                                      com.lifelink.persistence.mongo.MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override
    public Optional<User> findById(Long id) {
        return repository.findById(id).map(UserDocument::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email.trim().toLowerCase()).map(UserDocument::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email.trim().toLowerCase());
    }

    @Override
    public User save(User user) {
        boolean isNew = user.getId() == null;
        if (isNew) {
            user.assignMongoGeneratedId(sequenceGenerator.next(User.class.getName()));
        }
        user.prepareMongoPersistence(Instant.now());
        UserDocument saved = repository.save(UserDocument.fromDomain(user, isNew));
        saved.updateMetadataFrom(user);
        return user;
    }

    @Override
    public Page<User> findAll(Pageable pageable) {
        return repository.findAll(pageable).map(UserDocument::toDomain);
    }

    @Override
    public Page<User> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String email, String fullName, Pageable pageable) {
        return repository.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                email, fullName, pageable).map(UserDocument::toDomain);
    }

    @Override
    public Page<User> findByMembershipOrganizations(Collection<Long> organizationIds, String search,
                                                    Pageable pageable) {
        if (organizationIds == null || organizationIds.isEmpty()) return Page.empty(pageable);
        List<AggregationOperation> prefix = new ArrayList<>();
        prefix.add(Aggregation.match(Criteria.where("organizationId").in(organizationIds)));
        prefix.add(Aggregation.group("userId"));
        prefix.add(Aggregation.lookup("users", "_id", "_id", "user"));
        prefix.add(Aggregation.unwind("user"));
        if (search != null && !search.isBlank()) {
            Pattern literal = Pattern.compile(Pattern.quote(search.trim()), Pattern.CASE_INSENSITIVE);
            prefix.add(Aggregation.match(new Criteria().orOperator(
                    Criteria.where("user.email").regex(literal), Criteria.where("user.fullName").regex(literal))));
        }
        List<AggregationOperation> countPipeline = new ArrayList<>(prefix);
        countPipeline.add(Aggregation.count().as("total"));
        List<Document> totals = mongoTemplate.aggregate(Aggregation.newAggregation(countPipeline),
                "organization_memberships", Document.class).getMappedResults();
        long total = totals.isEmpty() ? 0 : ((Number) totals.getFirst().get("total")).longValue();

        List<AggregationOperation> contentPipeline = new ArrayList<>(prefix);
        Sort requestedSort = pageable.getSort().isSorted() ? pageable.getSort() : Sort.by(Sort.Order.asc("id"));
        Sort sort = Sort.by(requestedSort.stream()
                .map(order -> order.withProperty("id".equals(order.getProperty()) ? "_id" : order.getProperty()))
                .toList());
        contentPipeline.add(Aggregation.replaceRoot("user"));
        contentPipeline.add(Aggregation.sort(sort));
        contentPipeline.add(Aggregation.skip(pageable.getOffset()));
        contentPipeline.add(Aggregation.limit(pageable.getPageSize()));
        List<User> content = mongoTemplate.aggregate(Aggregation.newAggregation(contentPipeline),
                "organization_memberships", UserDocument.class).getMappedResults().stream()
                .map(UserDocument::toDomain).toList();
        return new PageImpl<>(content, pageable, total);
    }
}
