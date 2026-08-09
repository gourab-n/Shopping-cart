package repository.inventory;

import java.util.*;

public class InMemoryInventoryRepo implements InventoryRepo {
    private final Map<String, Integer> stock = new HashMap<>();

    @Override
    public int getQty(String productId) {
        return stock.getOrDefault(productId, 0);
    }

    @Override
    public void setQty(String productId, int qty) {
        stock.put(productId, qty);
    }

    @Override
    public void decrement(String productId, int qty) {
        int current = getQty(productId);
        if (current < qty) {
            throw new RuntimeException("Insufficient stock for " + productId);
        }
        stock.put(productId, current - qty);
    }
}
