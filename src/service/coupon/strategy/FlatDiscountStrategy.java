package service.coupon.strategy;

import models.Coupon;
import java.math.BigInteger;

public class FlatDiscountStrategy implements DiscountStrategy {

    @Override
    public BigInteger compute(Coupon coupon, BigInteger subtotal) {
        BigInteger amount = coupon.getFlatAmount();
        if (amount == null) {
            throw new RuntimeException("Flat coupon is missing flat amount");
        }
        // Never discount more than the subtotal
        return amount.compareTo(subtotal) > 0 ? subtotal : amount;
    }
}
