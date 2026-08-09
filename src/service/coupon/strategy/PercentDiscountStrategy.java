package service.coupon.strategy;

import models.Coupon;
import util.MoneyUtils;
import java.math.BigInteger;

public class PercentDiscountStrategy implements DiscountStrategy {

    @Override
    public BigInteger compute(Coupon coupon, BigInteger subtotal) {
        BigInteger raw = MoneyUtils.percentOf(subtotal, coupon.getPercent());
        if (coupon.getMaxDiscount() != null && raw.compareTo(coupon.getMaxDiscount()) > 0) {
            return coupon.getMaxDiscount();
        }
        return raw;
    }
}
