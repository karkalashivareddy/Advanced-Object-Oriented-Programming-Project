package com.lifelink.donor;

import com.lifelink.common.BloodGroup;
import com.lifelink.identity.User;
import com.lifelink.identity.UserRepository;
import com.lifelink.persistence.mongo.MongoSequenceGenerator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoDonorProfileRepositoryAdapter implements DonorProfileRepository {
    private final MongoDonorProfileDataRepository repository;
    private final MongoTemplate mongoTemplate;
    private final UserRepository users;
    private final MongoSequenceGenerator sequenceGenerator;

    public MongoDonorProfileRepositoryAdapter(MongoDonorProfileDataRepository repository,
                                              MongoTemplate mongoTemplate, UserRepository users,
                                              MongoSequenceGenerator sequenceGenerator) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.users = users;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override public Optional<DonorProfile> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override public Optional<DonorProfile> findByUserId(Long userId) {
        DonorProfileDocument document = mongoTemplate.findOne(Query.query(Criteria.where("userId").is(userId)),
                DonorProfileDocument.class);
        return Optional.ofNullable(document).map(this::toDomain);
    }

    @Override public DonorProfile save(DonorProfile profile) {
        boolean isNew = profile.getId() == null;
        if (isNew) profile.assignMongoGeneratedId(sequenceGenerator.next(DonorProfile.class.getName()));
        profile.prepareMongoPersistence(Instant.now());
        DonorProfileDocument saved = repository.save(DonorProfileDocument.fromDomain(profile, isNew));
        saved.updateMetadataFrom(profile);
        return profile;
    }

    @Override public Page<DonorProfile> findVisibleToUser(Long userId, Collection<Long> organizationIds,
            BloodGroup bloodGroup, DonorProfile.Availability availability, String city, String state,
            String search, Pageable pageable) {
        List<Long> visibleDonorIds = organizationIds.isEmpty() ? List.of()
                : mongoTemplate.getCollection("donations")
                        .distinct("donorId", new Document("organizationId", new Document("$in", organizationIds)),
                                Long.class).into(new ArrayList<>());
        Criteria visibility = new Criteria().orOperator(Criteria.where("userId").is(userId),
                Criteria.where("_id").in(visibleDonorIds));
        return search(new Criteria().andOperator(visibility,
                filterCriteria(bloodGroup, availability, city, state, search)), pageable);
    }

    @Override public Page<DonorProfile> searchAll(BloodGroup bloodGroup, DonorProfile.Availability availability,
            String city, String state, String search, Pageable pageable) {
        return search(filterCriteria(bloodGroup, availability, city, state, search), pageable);
    }

    @Override public Page<DonorProfile> searchOwned(Long userId, BloodGroup bloodGroup,
            DonorProfile.Availability availability, String city, String state, String search, Pageable pageable) {
        return search(new Criteria().andOperator(Criteria.where("userId").is(userId),
                filterCriteria(bloodGroup, availability, city, state, search)), pageable);
    }

    @Override public List<DonorProfile> findNearbyOptedIn(String bloodGroup, double originLatitude,
            double originLongitude, double minLatitude, double maxLatitude, double minLongitude,
            double maxLongitude, double radiusKm, Instant freshAfter, Pageable pageable) {
        List<Long> optedInDonorIds = mongoTemplate.getCollection("consents")
                .distinct("donorId", new Document("type", "LOCATION_DISCOVERY")
                        .append("granted", true).append("withdrawnAt", null), Long.class)
                .into(new ArrayList<>());
        if (optedInDonorIds.isEmpty()) return List.of();
        Document geoNear = new Document("near", new Document("type", "Point")
                .append("coordinates", List.of(originLongitude, originLatitude)))
                .append("distanceField", "distanceMeters")
                .append("maxDistance", radiusKm * 1000.0)
                .append("spherical", true)
                .append("key", "location")
                .append("query", new Document("bloodGroup", BloodGroup.valueOf(bloodGroup).name())
                        .append("availability", DonorProfile.Availability.AVAILABLE.name())
                        .append("_id", new Document("$in", optedInDonorIds))
                        .append("locationUpdatedAt", new Document("$gte", freshAfter)));
        List<Document> pipeline = new ArrayList<>();
        pipeline.add(new Document("$geoNear", geoNear));
        pipeline.add(new Document("$match", new Document("location.coordinates.0",
                        new Document("$gte", minLongitude).append("$lte", maxLongitude))
                .append("location.coordinates.1",
                        new Document("$gte", minLatitude).append("$lte", maxLatitude))));
        pipeline.add(new Document("$sort", new Document("distanceMeters", 1).append("_id", 1)));
        pipeline.add(new Document("$skip", pageable.getOffset()));
        pipeline.add(new Document("$limit", pageable.getPageSize()));
        return mongoTemplate.getCollection(mongoTemplate.getCollectionName(DonorProfileDocument.class))
                .aggregate(pipeline).into(new ArrayList<>()).stream()
                .map(document -> mongoTemplate.getConverter().read(DonorProfileDocument.class, document))
                .map(this::toDomain).toList();
    }

    private Page<DonorProfile> search(Criteria criteria, Pageable pageable) {
        List<DonorProfile> results = mongoTemplate.find(Query.query(criteria).with(pageable),
                DonorProfileDocument.class).stream().map(this::toDomain).toList();
        long count = mongoTemplate.count(Query.query(criteria), DonorProfileDocument.class);
        return new PageImpl<>(results, pageable, count);
    }

    private Criteria filterCriteria(BloodGroup bloodGroup, DonorProfile.Availability availability,
                                    String city, String state, String search) {
        List<Criteria> filters = new ArrayList<>();
        if (bloodGroup != null) filters.add(Criteria.where("bloodGroup").is(bloodGroup));
        if (availability != null) filters.add(Criteria.where("availability").is(availability));
        if (city != null) filters.add(Criteria.where("city").regex(Pattern.quote(city), "i"));
        if (state != null) filters.add(Criteria.where("state").regex(Pattern.quote(state), "i"));
        if (search != null) {
            List<Long> matchingUserIds = mongoTemplate.getCollection("users")
                    .distinct("_id", new Document("fullName",
                            new Document("$regex", Pattern.quote(search)).append("$options", "i")), Long.class)
                    .into(new ArrayList<>());
            filters.add(new Criteria().orOperator(
                    Criteria.where("publicId").regex(Pattern.quote(search), "i"),
                    Criteria.where("userId").in(matchingUserIds)));
        }
        return filters.isEmpty() ? new Criteria() : new Criteria().andOperator(filters.toArray(Criteria[]::new));
    }

    private DonorProfile toDomain(DonorProfileDocument document) {
        User user = users.findById(document.getUserIdForMapping())
                .orElseThrow(() -> new IllegalStateException("Donor profile references a missing user"));
        return document.toDomain(user);
    }
}
