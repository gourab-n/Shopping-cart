package service.user;

import models.User;
import repository.user.UserRepo;
import java.util.UUID;

public class UserService {
    private final UserRepo userRepo;

    public UserService(UserRepo userRepo) {
        this.userRepo = userRepo;
    }

    public User register(String name, String email, String phone, String password) {
        if (email == null || email.trim().isEmpty()) {
            throw new RuntimeException("Email is required");
        }
        if (password == null || password.isEmpty()) {
            throw new RuntimeException("Password is required");
        }
        if (userRepo.findByEmail(email.trim()).isPresent()) {
            throw new RuntimeException("Email already registered");
        }
        String hash = hashPassword(password);
        User user = new User(
                UUID.randomUUID().toString(),
                name == null ? "" : name.trim(),
                email.trim(),
                phone == null ? "" : phone.trim(),
                hash);
        return userRepo.save(user);
    }

    public User getUser(String userId) {
        return userRepo.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found: " + userId));
    }

    public User getUserByEmail(String email) {
        return userRepo.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("Invalid email or password"));
    }

    public boolean verifyPassword(User user, String password) {
        return hashPassword(password).equals(user.getPasswordHash());
    }

    private String hashPassword(String password) {
        return String.valueOf(password.hashCode());
    }
}
