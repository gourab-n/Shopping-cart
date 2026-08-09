package models;

import enums.CouponType;
import java.math.BigInteger;

public class Coupon {
    private final String couponCode;
    private final CouponType type;
    private final BigInteger minSubtotal;
    private final boolean isActive;
    private final BigInteger flatAmount;
    private final int percent;
    private final BigInteger maxDiscount;

    private Coupon(
            String couponCode,
            CouponType type,
            BigInteger minSubtotal,
            boolean isActive,
            BigInteger flatAmount,
            int percent,
            BigInteger maxDiscount) {
        this.couponCode = couponCode;
        this.type = type;
        this.minSubtotal = minSubtotal;
        this.isActive = isActive;
        this.flatAmount = flatAmount;
        this.percent = percent;
        this.maxDiscount = maxDiscount;
    }

    public static Coupon flat(
            String couponCode,
            BigInteger flatAmount,
            BigInteger minSubtotal,
            boolean isActive) {
        return new Coupon(couponCode, CouponType.FLAT, minSubtotal, isActive,
                flatAmount, 0, null);
    }

    public static Coupon percent(
            String couponCode,
            int percent,
            BigInteger maxDiscount,
            BigInteger minSubtotal,
            boolean isActive) {
        return new Coupon(couponCode, CouponType.PERCENT, minSubtotal, isActive,
                null, percent, maxDiscount);
    }

    public String getCouponCode() {
        return couponCode;
    }

    public CouponType getType() {
        return type;
    }

    public BigInteger getMinSubtotal() {
        return minSubtotal;
    }

    public boolean isActive() {
        return isActive;
    }

    public BigInteger getFlatAmount() {
        return flatAmount;
    }

    public int getPercent() {
        return percent;
    }

    public BigInteger getMaxDiscount() {
        return maxDiscount;
    }
}
