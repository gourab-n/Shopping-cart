package repository.cart;

import models.Cart;
import java.util.*;

public class InMemoryCartRepo implements CartRepo {
    private final Map<String, Cart> carts = new HashMap<>();

    @Override
    public Optional<Cart> findByUserId(String userId) {
        return Optional.ofNullable(carts.get(userId));
    }

    @Override
    public Cart save(Cart cart) {
        carts.put(cart.getUserId(), cart);
        return cart;
    }
}
