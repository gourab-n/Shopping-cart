package service.inventory;

import repository.inventory.InventoryRepo;

public class InventoryService {
    private final InventoryRepo inventoryRepo;

    public InventoryService(InventoryRepo inventoryRepo) {
        this.inventoryRepo = inventoryRepo;
    }

    public int getStock(String productId) {
        return inventoryRepo.getQty(productId);
    }

    public boolean hasStock(String productId, int qty) {
        return inventoryRepo.getQty(productId) >= qty;
    }

    public void assertStock(String productId, int qty) {
        if (!hasStock(productId, qty)) {
            throw new RuntimeException("Insufficient stock for " + productId);
        }
    }
}
