package service.cart;

import models.Cart;
import models.CartItem;
import repository.cart.CartRepo;
import service.auth.AuthService;
import service.coupon.CouponService;
import service.inventory.InventoryService;
import service.product.ProductService;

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
        return getCartForUser(userId);
    }

    public Cart addItem(String sessionId, String productId, int qty) {
        String userId = authService.validateSession(sessionId);
        if (qty <= 0) throw new RuntimeException("Quantity must be > 0");
        productService.getProduct(productId);
        inventoryService.assertStock(productId, qty);

        Cart cart = getCartForUser(userId);
        var existing = cart.getItems().stream()
            .filter(i -> i.getProductId().equals(productId))
            .findFirst();

        if (existing.isPresent()) {
            int newQty = existing.get().getQty() + qty;
            inventoryService.assertStock(productId, newQty);
            existing.get().setQty(newQty);
        } else {
            cart.getItems().add(new CartItem(productId, qty));
        }
        return cartRepo.save(cart);
    }

    public Cart updateQty(String sessionId, String productId, int qty) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        if (qty <= 0) {
            cart.getItems().removeIf(i -> i.getProductId().equals(productId));
            return cartRepo.save(cart);
        }
        inventoryService.assertStock(productId, qty);
        cart.getItems().stream()
            .filter(i -> i.getProductId().equals(productId))
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Item not in cart"))
            .setQty(qty);
        return cartRepo.save(cart);
    }

    public Cart removeItem(String sessionId, String productId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        cart.getItems().removeIf(i -> i.getProductId().equals(productId));
        return cartRepo.save(cart);
    }

    public Cart applyCoupon(String sessionId, String couponCode) {
        String userId = authService.validateSession(sessionId);
        if (couponCode == null || couponCode.trim().isEmpty()) {
            throw new RuntimeException("Coupon code is required");
        }
        // Validate exists + active before attaching (min subtotal checked at pricing time)
        couponService.getCoupon(couponCode.trim());

        Cart cart = getCartForUser(userId);
        cart.setCouponCode(couponCode.trim().toUpperCase());
        return cartRepo.save(cart);
    }

    public Cart clearCoupon(String sessionId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        cart.setCouponCode(null);
        return cartRepo.save(cart);
    }

    public Cart clearCart(String sessionId) {
        String userId = authService.validateSession(sessionId);
        Cart cart = getCartForUser(userId);
        cart.getItems().clear();
        cart.setCouponCode(null);
        return cartRepo.save(cart);
    }

    private Cart getCartForUser(String userId) {
        return cartRepo.findByUserId(userId)
            .orElseGet(() -> cartRepo.save(new Cart(userId)));
    }
}
