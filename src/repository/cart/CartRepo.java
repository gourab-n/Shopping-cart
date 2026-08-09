package repository.cart;

import models.Cart;
import java.util.Optional;

public interface CartRepo {
    Optional<Cart> findByUserId(String userId);
    Cart save(Cart cart);
}
