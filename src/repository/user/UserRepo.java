package repository.user;

import models.User;
import java.util.Optional;

public interface UserRepo {
    Optional<User> findById(String userId);
    Optional<User> findByEmail(String email);
    User save(User user);
}
