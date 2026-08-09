package service.coupon.strategy;

import enums.CouponType;
import java.util.EnumMap;
import java.util.Map;

/**
 * Maps each CouponType to its DiscountStrategy implementation.
 */
public class DiscountStrategyFactory {
    private final Map<CouponType, DiscountStrategy> strategies = new EnumMap<>(CouponType.class);

    public DiscountStrategyFactory() {
        strategies.put(CouponType.FLAT, new FlatDiscountStrategy());
        strategies.put(CouponType.PERCENT, new PercentDiscountStrategy());
    }

    public DiscountStrategy getStrategy(CouponType type) {
        DiscountStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new RuntimeException("No discount strategy registered for: " + type);
        }
        return strategy;
    }
}
