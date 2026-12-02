package com.lifelink.identity;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "login_attempts")
public class LoginAttemptDocument {
    @Id
    private Long id;
    @Indexed(unique = true, name = "uq_login_attempts_email")
    private String email;
    private int failedCount;
    private Instant lockedUntil;

    protected LoginAttemptDocument() {
    }

    static LoginAttemptDocument fromDomain(LoginAttempt attempt) {
        LoginAttemptDocument document = new LoginAttemptDocument();
        document.id = attempt.getId();
        document.email = attempt.getEmail();
        document.failedCount = attempt.getFailedCount();
        document.lockedUntil = attempt.getLockedUntil();
        return document;
    }

    LoginAttempt toDomain() {
        LoginAttempt attempt = new LoginAttempt(email);
        attempt.restoreMongoState(id, failedCount, lockedUntil);
        return attempt;
    }

    Long getId() { return id; }
    String getEmail() { return email; }
    int getFailedCount() { return failedCount; }
    Instant getLockedUntil() { return lockedUntil; }
}
