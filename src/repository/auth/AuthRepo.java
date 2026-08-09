package repository.auth;

import models.Session;
import java.util.Optional;

public interface AuthRepo {
    Session save(Session session);
    Optional<Session> findBySessionId(String sessionId);
    void delete(String sessionId);
}
