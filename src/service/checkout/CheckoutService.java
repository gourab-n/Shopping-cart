package service.checkout;

import models.Cart;
import models.CartItem;
import models.CartTotal;
import models.CheckoutResult;
import repository.inventory.InventoryRepo;
import repository.product.ProductRepo;
import service.auth.AuthService;
import service.cart.CartService;
import service.pricing.PricingService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;

public class CheckoutService {
    private final CartService cartService;
    private final PricingService pricingService;
    private final ProductRepo productRepo;
    private final InventoryRepo inventoryRepo;
    private final AuthService authService;

    public CheckoutService(CartService cartService, PricingService pricingService,
                           ProductRepo productRepo, InventoryRepo inventoryRepo,
                           AuthService authService) {
        this.cartService = cartService;
        this.pricingService = pricingService;
        this.productRepo = productRepo;
        this.inventoryRepo = inventoryRepo;
        this.authService = authService;
    }

    public CheckoutResult checkout(String sessionId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = cartService.getCart(sessionId);

        if (cart.getItems().isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }

        for (CartItem item : cart.getItems()) {
            if (item.getQty() <= 0) {
                throw new RuntimeException("Invalid quantity for " + item.getProductId());
            }
            productRepo.findById(item.getProductId())
                .orElseThrow(() -> new RuntimeException("Product not found"));
            if (inventoryRepo.getQty(item.getProductId()) < item.getQty()) {
                throw new RuntimeException("Insufficient stock for " + item.getProductId());
            }
        }

        CartTotal pricing = pricingService.calculate(cart);
        var itemsSnapshot = new ArrayList<CartItem>();
        for (CartItem item : cart.getItems()) {
            itemsSnapshot.add(new CartItem(item.getProductId(), item.getQty()));
            inventoryRepo.decrement(item.getProductId(), item.getQty());
        }

        cartService.clearCart(sessionId);

        return new CheckoutResult(
            UUID.randomUUID().toString(), userId, itemsSnapshot,
            pricing.getSubtotal(), pricing.getDiscount(), pricing.getTotal(),
            pricing.getAppliedCouponCode(), LocalDateTime.now());
    }
}
