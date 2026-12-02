package com.lifelink.persistence.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "lifelink_sequences")
public class MongoSequence {
    @Id
    private String id;
    private long value;

    protected MongoSequence() {
    }

    public MongoSequence(String id, long value) {
        this.id = id;
        this.value = value;
    }

    public long getValue() {
        return value;
    }
}
