package repository.coupon;

import models.Coupon;
import java.util.*;

public class InMemoryCouponRepo implements CouponRepo {
    private final Map<String, Coupon> coupons = new HashMap<>();

    @Override
    public Optional<Coupon> findByCode(String code) {
        return Optional.ofNullable(coupons.get(code.toUpperCase()));
    }

    @Override
    public Coupon save(Coupon coupon) {
        coupons.put(coupon.getCouponCode().toUpperCase(), coupon);
        return coupon;
    }
}
