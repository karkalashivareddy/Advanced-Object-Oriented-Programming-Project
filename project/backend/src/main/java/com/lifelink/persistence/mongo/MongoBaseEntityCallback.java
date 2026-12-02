package com.lifelink.persistence.mongo;

import com.lifelink.common.BaseEntity;
import java.time.Instant;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

@Component
@Profile("mongodb")
public class MongoBaseEntityCallback implements BeforeConvertCallback<Object> {
    private final ObjectProvider<MongoSequenceGenerator> sequenceGenerators;

    public MongoBaseEntityCallback(ObjectProvider<MongoSequenceGenerator> sequenceGenerators) {
        this.sequenceGenerators = sequenceGenerators;
    }

    @Override
    public Object onBeforeConvert(Object entity, String collection) {
        if (entity instanceof BaseEntity baseEntity) {
            if (baseEntity.getId() == null) {
                baseEntity.assignMongoGeneratedId(
                        sequenceGenerators.getObject().next(entity.getClass().getSimpleName()));
            }
            baseEntity.prepareMongoPersistence(Instant.now());
        }
        return entity;
    }
}
