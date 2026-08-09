package service.inventory;

import repository.inventory.InventoryRepo;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-product locking (tradeoff 1B) on writes only.
 * Reads are lock-free (AtomicInteger / ConcurrentHashMap are enough);
 * assertStock is advisory — hard enforce is decrement / checkout.
 */
public class InventoryService {
    private final InventoryRepo inventoryRepo;
    private final ConcurrentHashMap<String, Object> productLocks = new ConcurrentHashMap<>();

    public InventoryService(InventoryRepo inventoryRepo) {
        this.inventoryRepo = inventoryRepo;
    }

    private Object lockFor(String productId) {
        return productLocks.computeIfAbsent(productId, id -> new Object());
    }

    public int getStock(String productId) {
        return inventoryRepo.getQty(productId);
    }

    public boolean hasStock(String productId, int qty) {
        return inventoryRepo.getQty(productId) >= qty;
    }

    public void assertStock(String productId, int qty) {
        if (inventoryRepo.getQty(productId) < qty) {
            throw new RuntimeException("Insufficient stock for " + productId);
        }
    }

    /** Restock / seed: add qty to current stock (starts at 0 if missing). */
    public void incrementStock(String productId, int qty) {
        if (qty <= 0) {
            throw new RuntimeException("Increment quantity must be > 0");
        }
        synchronized (lockFor(productId)) {
            inventoryRepo.increment(productId, qty);
        }
    }

    public void decrement(String productId, int qty) {
        synchronized (lockFor(productId)) {
            inventoryRepo.decrement(productId, qty);
        }
    }
}
