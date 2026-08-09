package models;

import java.time.LocalDateTime;

public class Session {
    private final String sessionId;
    private final String userId;
    private final LocalDateTime expiry;

    public Session(String sessionId, String userId, LocalDateTime expiry) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.expiry = expiry;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getUserId() {
        return userId;
    }

    public LocalDateTime getExpiry() {
        return expiry;
    }
}
