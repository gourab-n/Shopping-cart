package service.pricing;

import models.Cart;
import models.CartItem;
import models.CartTotal;
import repository.product.ProductRepo;
import service.coupon.CouponService;
import util.MoneyUtils;
import java.math.BigInteger;

public class PricingService {
    private final ProductRepo productRepo;
    private final CouponService couponService;

    public PricingService(ProductRepo productRepo, CouponService couponService) {
        this.productRepo = productRepo;
        this.couponService = couponService;
    }

    public CartTotal calculate(Cart cart) {
        BigInteger subtotal = BigInteger.ZERO;

        for (CartItem item : cart.getItems()) {
            var product = productRepo.findById(item.getProductId())
                .orElseThrow(() -> new RuntimeException("Product not found"));
            subtotal = subtotal.add(
                product.getPrice().multiply(BigInteger.valueOf(item.getQty())));
        }

        BigInteger discount = BigInteger.ZERO;
        String appliedCode = null;

        if (cart.getCouponCode() != null) {
            var coupon = couponService.getCoupon(cart.getCouponCode());
            discount = couponService.computeDiscount(coupon, subtotal);
            appliedCode = coupon.getCouponCode();
        }

        return new CartTotal(subtotal, discount,
            MoneyUtils.subtract(subtotal, discount), appliedCode);
    }
}
