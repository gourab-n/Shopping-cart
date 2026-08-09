package models;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Cart {
    private final String userId;
    private final Map<String, CartItem> itemsByProductId;
    private volatile String couponCode;

    public Cart(String userId) {
        this.userId = userId;
        this.itemsByProductId = new ConcurrentHashMap<>();
    }

    public String getUserId() {
        return userId;
    }

    /** Live concurrent view of cart lines (keyed by productId). */
    public Map<String, CartItem> getItemsByProductId() {
        return itemsByProductId;
    }

    /** Snapshot-friendly collection for pricing/checkout iteration. */
    public Collection<CartItem> getItems() {
        return itemsByProductId.values();
    }

    public String getCouponCode() {
        return couponCode;
    }

    public void setCouponCode(String couponCode) {
        this.couponCode = couponCode;
    }
}
