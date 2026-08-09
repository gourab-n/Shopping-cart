package service.checkout;

import models.Cart;
import models.CartItem;
import models.CartTotal;
import models.CheckoutResult;
import repository.product.ProductRepo;
import service.auth.AuthService;
import service.cart.CartService;
import service.inventory.InventoryService;
import service.pricing.PricingService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;

/**
 * Whole-method synchronization (tradeoff 2A): only one checkout runs at a time.
 * Also locks the user's Cart (3A) for the critical section.
 */
public class CheckoutService {
    private final CartService cartService;
    private final PricingService pricingService;
    private final ProductRepo productRepo;
    private final InventoryService inventoryService;
    private final AuthService authService;

    public CheckoutService(CartService cartService, PricingService pricingService,
                           ProductRepo productRepo, InventoryService inventoryService,
                           AuthService authService) {
        this.cartService = cartService;
        this.pricingService = pricingService;
        this.productRepo = productRepo;
        this.inventoryService = inventoryService;
        this.authService = authService;
    }

    public CheckoutResult checkout(String sessionId) {
        synchronized (this) {
            String userId = authService.validateSession(sessionId);
            Cart cart = cartService.getCart(sessionId);

            synchronized (cart) {
                if (cart.getItems().isEmpty()) {
                    throw new RuntimeException("Cart is empty");
                }

                var itemsSnapshot = new ArrayList<CartItem>();
                for (CartItem item : cart.getItems()) {
                    if (item.getQty() <= 0) {
                        throw new RuntimeException("Invalid quantity for " + item.getProductId());
                    }
                    productRepo.findById(item.getProductId())
                        .orElseThrow(() -> new RuntimeException("Product not found"));
                    inventoryService.assertStock(item.getProductId(), item.getQty());
                    itemsSnapshot.add(new CartItem(item.getProductId(), item.getQty()));
                }

                CartTotal pricing = pricingService.calculate(cart);

                for (CartItem item : itemsSnapshot) {
                    inventoryService.decrement(item.getProductId(), item.getQty());
                }

                cartService.clearCartUnlocked(cart);

                return new CheckoutResult(
                    UUID.randomUUID().toString(), userId, itemsSnapshot,
                    pricing.getSubtotal(), pricing.getDiscount(), pricing.getTotal(),
                    pricing.getAppliedCouponCode(), LocalDateTime.now());
            }
        }
    }
}
