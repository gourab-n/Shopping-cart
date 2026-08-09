package service.coupon.strategy;

import models.Coupon;
import java.math.BigInteger;

/**
 * Strategy for computing how much discount a coupon applies to a subtotal.
 * Min-subtotal / active checks stay in CouponService; strategies only do the math.
 */
public interface DiscountStrategy {
    BigInteger compute(Coupon coupon, BigInteger subtotal);
}
