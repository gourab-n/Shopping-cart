package models;

import java.math.BigInteger;

public class CartTotal {
    private final BigInteger subtotal;
    private final BigInteger discount;
    private final BigInteger total;
    private final String appliedCouponCode;

    public CartTotal(BigInteger subtotal, BigInteger discount, BigInteger total, String appliedCouponCode) {
        this.subtotal = subtotal;
        this.discount = discount;
        this.total = total;
        this.appliedCouponCode = appliedCouponCode;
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

    public String getAppliedCouponCode() {
        return appliedCouponCode;
    }
}
