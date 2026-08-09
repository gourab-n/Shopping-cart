package service.auth;

import models.Session;
import repository.auth.AuthRepo;
import service.user.UserService;
import java.time.LocalDateTime;
import java.util.UUID;

public class AuthService {
    private static final int SESSION_HOURS = 24;
    private final AuthRepo authRepo;
    private final UserService userService;

    public AuthService(AuthRepo authRepo, UserService userService) {
        this.authRepo = authRepo;
        this.userService = userService;
    }

    public String signup(String name, String email, String phone, String password) {
        var user = userService.register(name, email, phone, password);
        return createSession(user.getUserId());
    }

    public String login(String email, String password) {
        var user = userService.getUserByEmail(email);
        if (!userService.verifyPassword(user, password)) {
            throw new RuntimeException("Invalid email or password");
        }
        return createSession(user.getUserId());
    }

    public String validateSession(String sessionId) {
        Session session = authRepo.findBySessionId(sessionId)
            .orElseThrow(() -> new RuntimeException("Invalid session"));
        if (session.getExpiry().isBefore(LocalDateTime.now())) {
            authRepo.delete(sessionId);
            throw new RuntimeException("Session expired");
        }
        return session.getUserId();
    }

    public void logout(String sessionId) {
        authRepo.delete(sessionId);
    }

    private String createSession(String userId) {
        String sessionId = UUID.randomUUID().toString();
        Session session = new Session(sessionId, userId,
            LocalDateTime.now().plusHours(SESSION_HOURS));
        authRepo.save(session);
        return sessionId;
    }
}
