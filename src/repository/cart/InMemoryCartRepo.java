package repository.cart;

import models.Cart;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryCartRepo implements CartRepo {
    private final Map<String, Cart> carts = new ConcurrentHashMap<>();

    @Override
    public Optional<Cart> findByUserId(String userId) {
        return Optional.ofNullable(carts.get(userId));
    }

    @Override
    public Cart save(Cart cart) {
        carts.put(cart.getUserId(), cart);
        return cart;
    }

    @Override
    public Cart getOrCreate(String userId) {
        return carts.computeIfAbsent(userId, Cart::new);
    }
}
