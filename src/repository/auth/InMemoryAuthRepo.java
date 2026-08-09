package repository.auth;

import models.Session;
import java.util.*;

public class InMemoryAuthRepo implements AuthRepo {
    private final Map<String, Session> sessions = new HashMap<>();

    @Override
    public Session save(Session session) {
        sessions.put(session.getSessionId(), session);
        return session;
    }

    @Override
    public Optional<Session> findBySessionId(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    @Override
    public void delete(String sessionId) {
        sessions.remove(sessionId);
    }
}
