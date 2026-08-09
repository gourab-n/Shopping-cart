package repository.inventory;

public interface InventoryRepo {
    int getQty(String productId);
    void setQty(String productId, int qty);
    void decrement(String productId, int qty);
}
