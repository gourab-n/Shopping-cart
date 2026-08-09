package repository.coupon;

import models.Coupon;
import java.util.Optional;

public interface CouponRepo {
    Optional<Coupon> findByCode(String code);
    Coupon save(Coupon coupon);
}
