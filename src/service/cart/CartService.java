package service.cart;

import models.Cart;
import models.CartItem;
import repository.cart.CartRepo;
import service.auth.AuthService;
import service.coupon.CouponService;
import service.inventory.InventoryService;
import service.product.ProductService;

/**
 * Cart mutations synchronize on the Cart instance (tradeoff 3A) so the same
 * user's parallel add/update/remove/coupon/clear/checkout cannot interleave.
 */
public class CartService {
    private final CartRepo cartRepo;
    private final ProductService productService;
    private final InventoryService inventoryService;
    private final AuthService authService;
    private final CouponService couponService;

    public CartService(CartRepo cartRepo, ProductService productService,
                       InventoryService inventoryService, AuthService authService,
                       CouponService couponService) {
        this.cartRepo = cartRepo;
        this.productService = productService;
        this.inventoryService = inventoryService;
        this.authService = authService;
        this.couponService = couponService;
    }

    public Cart getCart(String sessionId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            return cart;
        }
    }

    public Cart addItem(String sessionId, String productId, int qty) {
        String userId = authService.validateSession(sessionId);
        if (qty <= 0) throw new RuntimeException("Quantity must be > 0");
        productService.getProduct(productId);

        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            inventoryService.assertStock(productId, qty);
            CartItem existing = cart.getItemsByProductId().get(productId);
            if (existing != null) {
                int newQty = existing.getQty() + qty;
                inventoryService.assertStock(productId, newQty);
                existing.setQty(newQty);
            } else {
                cart.getItemsByProductId().put(productId, new CartItem(productId, qty));
            }
            return cartRepo.save(cart);
        }
    }

    public Cart updateQty(String sessionId, String productId, int qty) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            if (qty <= 0) {
                cart.getItemsByProductId().remove(productId);
                return cartRepo.save(cart);
            }
            inventoryService.assertStock(productId, qty);
            CartItem existing = cart.getItemsByProductId().get(productId);
            if (existing == null) {
                throw new RuntimeException("Item not in cart");
            }
            existing.setQty(qty);
            return cartRepo.save(cart);
        }
    }

    public Cart removeItem(String sessionId, String productId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            cart.getItemsByProductId().remove(productId);
            return cartRepo.save(cart);
        }
    }

    public Cart applyCoupon(String sessionId, String couponCode) {
        String userId = authService.validateSession(sessionId);
        if (couponCode == null || couponCode.trim().isEmpty()) {
            throw new RuntimeException("Coupon code is required");
        }
        couponService.getCoupon(couponCode.trim());

        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            cart.setCouponCode(couponCode.trim().toUpperCase());
            return cartRepo.save(cart);
        }
    }

    public Cart clearCoupon(String sessionId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            cart.setCouponCode(null);
            return cartRepo.save(cart);
        }
    }

    public Cart clearCart(String sessionId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        synchronized (cart) {
            cart.getItemsByProductId().clear();
            cart.setCouponCode(null);
            return cartRepo.save(cart);
        }
    }

    /** Clear while caller already holds {@code synchronized (cart)} (reentrant). */
    public void clearCartUnlocked(Cart cart) {
        cart.getItemsByProductId().clear();
        cart.setCouponCode(null);
        cartRepo.save(cart);
    }

    private Cart getCartForUser(String userId) {
        return cartRepo.getOrCreate(userId);
    }
}
