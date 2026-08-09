package models;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;

public class CheckoutResult {
    private final String orderId;
    private final String userId;
    private final List<CartItem> items;
    private final BigInteger subtotal;
    private final BigInteger discount;
    private final BigInteger total;
    private final String couponCode;
    private final LocalDateTime checkedOutAt;

    public CheckoutResult(
            String orderId,
            String userId,
            List<CartItem> items,
            BigInteger subtotal,
            BigInteger discount,
            BigInteger total,
            String couponCode,
            LocalDateTime checkedOutAt) {
        this.orderId = orderId;
        this.userId = userId;
        this.items = items;
        this.subtotal = subtotal;
        this.discount = discount;
        this.total = total;
        this.couponCode = couponCode;
        this.checkedOutAt = checkedOutAt;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getUserId() {
        return userId;
    }

    public List<CartItem> getItems() {
        return items;
    }

    public BigInteger getSubtotal() {
        return subtotal;
    }

    public BigInteger getDiscount() {
        return discount;
    }

    public BigInteger getTotal() {
        return total;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public LocalDateTime getCheckedOutAt() {
        return checkedOutAt;
    }
}
