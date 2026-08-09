package repository.inventory;

public interface InventoryRepo {
    int getQty(String productId);
    void increment(String productId, int qty);
    void decrement(String productId, int qty);
}
