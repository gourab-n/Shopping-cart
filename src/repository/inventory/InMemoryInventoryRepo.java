package repository.inventory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class InMemoryInventoryRepo implements InventoryRepo {
    private final Map<String, AtomicInteger> stock = new ConcurrentHashMap<>();

    @Override
    public int getQty(String productId) {
        AtomicInteger qty = stock.get(productId);
        return qty == null ? 0 : qty.get();
    }

    @Override
    public void increment(String productId, int qty) {
        stock.computeIfAbsent(productId, id -> new AtomicInteger(0)).addAndGet(qty);
    }

    @Override
    public void decrement(String productId, int qty) {
        AtomicInteger current = stock.get(productId);
        if (current == null) {
            throw new RuntimeException("Insufficient stock for " + productId);
        }
        while (true) {
            int observed = current.get();
            if (observed < qty) {
                throw new RuntimeException("Insufficient stock for " + productId);
            }
            if (current.compareAndSet(observed, observed - qty)) {
                return;
            }
        }
    }
}
