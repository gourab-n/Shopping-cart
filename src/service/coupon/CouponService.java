package service.coupon;

import models.Coupon;
import repository.coupon.CouponRepo;
import service.coupon.strategy.DiscountStrategy;
import service.coupon.strategy.DiscountStrategyFactory;
import java.math.BigInteger;

public class CouponService {
    private final CouponRepo couponRepo;
    private final DiscountStrategyFactory strategyFactory;

    public CouponService(CouponRepo couponRepo) {
        this(couponRepo, new DiscountStrategyFactory());
    }

    public CouponService(CouponRepo couponRepo, DiscountStrategyFactory strategyFactory) {
        this.couponRepo = couponRepo;
        this.strategyFactory = strategyFactory;
    }

    public Coupon getCoupon(String code) {
        Coupon coupon = couponRepo.findByCode(code)
            .orElseThrow(() -> new RuntimeException("Coupon not found"));
        if (!coupon.isActive()) {
            throw new RuntimeException("Coupon is not active");
        }
        return coupon;
    }

    public BigInteger computeDiscount(Coupon coupon, BigInteger subtotal) {
        if (subtotal.compareTo(coupon.getMinSubtotal()) < 0) {
            throw new RuntimeException("Minimum subtotal not met for coupon");
        }

        DiscountStrategy strategy = strategyFactory.getStrategy(coupon.getType());
        return strategy.compute(coupon, subtotal);
    }
}
