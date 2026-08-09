import models.Cart;
import models.CartItem;
import models.CartTotal;
import models.CheckoutResult;
import models.Coupon;
import models.Product;
import repository.auth.AuthRepo;
import repository.auth.InMemoryAuthRepo;
import repository.cart.CartRepo;
import repository.cart.InMemoryCartRepo;
import repository.coupon.CouponRepo;
import repository.coupon.InMemoryCouponRepo;
import repository.inventory.InMemoryInventoryRepo;
import repository.inventory.InventoryRepo;
import repository.product.InMemoryProductRepo;
import repository.product.ProductRepo;
import repository.user.InMemoryUserRepo;
import repository.user.UserRepo;
import service.auth.AuthService;
import service.cart.CartService;
import service.checkout.CheckoutService;
import service.coupon.CouponService;
import service.inventory.InventoryService;
import service.pricing.PricingService;
import service.product.ProductService;
import service.user.UserService;
import util.MoneyUtils;

import java.util.Scanner;

public class Main {

    private final ProductService productService;
    private final InventoryService inventoryService;
    private final AuthService authService;
    private final CartService cartService;
    private final PricingService pricingService;
    private final CheckoutService checkoutService;
    private final Scanner scanner;

    private String sessionId;

    public Main(
            ProductService productService,
            InventoryService inventoryService,
            AuthService authService,
            CartService cartService,
            PricingService pricingService,
            CheckoutService checkoutService) {
        this.productService = productService;
        this.inventoryService = inventoryService;
        this.authService = authService;
        this.cartService = cartService;
        this.pricingService = pricingService;
        this.checkoutService = checkoutService;
        this.scanner = new Scanner(System.in);
    }

    public static void main(String[] args) {
        ProductRepo productRepo = new InMemoryProductRepo();
        UserRepo userRepo = new InMemoryUserRepo();
        InventoryRepo inventoryRepo = new InMemoryInventoryRepo();
        CartRepo cartRepo = new InMemoryCartRepo();
        CouponRepo couponRepo = new InMemoryCouponRepo();
        AuthRepo authRepo = new InMemoryAuthRepo();

        ProductService productService = new ProductService(productRepo);
        InventoryService inventoryService = new InventoryService(inventoryRepo);
        UserService userService = new UserService(userRepo);
        AuthService authService = new AuthService(authRepo, userService);
        CouponService couponService = new CouponService(couponRepo);
        PricingService pricingService = new PricingService(productRepo, couponService);
        CartService cartService = new CartService(
                cartRepo, productService, inventoryService, authService, couponService);
        CheckoutService checkoutService = new CheckoutService(
                cartService, pricingService, productRepo, inventoryService, authService);

        seedProducts(productRepo, inventoryService);
        seedCoupons(couponRepo);
        seedUsers(userService);

        new Main(
                productService,
                inventoryService,
                authService,
                cartService,
                pricingService,
                checkoutService
        ).run();
    }

    private void run() {
        System.out.println("=================================");
        System.out.println("     Shopping Cart Store");
        System.out.println("=================================");
        System.out.println("Seed logins:");
        System.out.println("  alice@example.com / password123");
        System.out.println("  bob@example.com   / secret");
        System.out.println("Coupons: SAVE10, FLAT8");
        System.out.println();

        boolean running = true;
        while (running) {
            try {
                if (sessionId == null) {
                    running = guestMenu();
                } else {
                    running = loggedInMenu();
                }
            } catch (RuntimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }

        System.out.println("Goodbye!");
        scanner.close();
    }

    private boolean guestMenu() {
        System.out.println("\n--- Guest Menu ---");
        System.out.println("1. Sign up");
        System.out.println("2. Login");
        System.out.println("3. View products");
        System.out.println("0. Exit");
        System.out.print("Choice: ");

        String choice = scanner.nextLine().trim();
        switch (choice) {
            case "1":
                doSignup();
                break;
            case "2":
                doLogin();
                break;
            case "3":
                viewProducts();
                break;
            case "0":
                return false;
            default:
                System.out.println("Invalid choice.");
                break;
        }
        return true;
    }

    private boolean loggedInMenu() {
        System.out.println("\n--- Store Menu (logged in) ---");
        System.out.println("1. View products");
        System.out.println("2. View cart");
        System.out.println("3. Add item to cart");
        System.out.println("4. Update item quantity");
        System.out.println("5. Remove item from cart");
        System.out.println("6. Apply coupon");
        System.out.println("7. Clear coupon");
        System.out.println("8. View cart pricing");
        System.out.println("9. Checkout");
        System.out.println("10. Logout");
        System.out.println("0. Exit");
        System.out.print("Choice: ");

        String choice = scanner.nextLine().trim();
        switch (choice) {
            case "1":
                viewProducts();
                break;
            case "2":
                viewCart();
                break;
            case "3":
                addItem();
                break;
            case "4":
                updateQty();
                break;
            case "5":
                removeItem();
                break;
            case "6":
                applyCoupon();
                break;
            case "7":
                clearCoupon();
                break;
            case "8":
                viewPricing();
                break;
            case "9":
                doCheckout();
                break;
            case "10":
                doLogout();
                break;
            case "0":
                return false;
            default:
                System.out.println("Invalid choice.");
                break;
        }
        return true;
    }

    private void doSignup() {
        System.out.print("Name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Phone: ");
        String phone = scanner.nextLine().trim();
        System.out.print("Password: ");
        String password = scanner.nextLine();

        sessionId = authService.signup(name, email, phone, password);
        System.out.println("Signed up and logged in. Session: " + sessionId);
    }

    private void doLogin() {
        System.out.print("Email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Password: ");
        String password = scanner.nextLine();

        sessionId = authService.login(email, password);
        System.out.println("Login successful. Session: " + sessionId);
    }

    private void doLogout() {
        authService.logout(sessionId);
        sessionId = null;
        System.out.println("Logged out.");
    }

    private void viewProducts() {
        System.out.println("\n=== Products ===");
        for (Product p : productService.listProducts()) {
            int stock = inventoryService.getStock(p.getProductId());
            System.out.println(p.getProductId() + " | " + p.getProductName()
                    + " | " + MoneyUtils.format(p.getPrice())
                    + " | stock=" + stock);
            System.out.println("    " + p.getDescription());
        }
    }

    private void viewCart() {
        Cart cart = cartService.getCart(sessionId);
        System.out.println("\n=== Your Cart ===");
        if (cart.getItems().isEmpty()) {
            System.out.println("(empty)");
        } else {
            for (CartItem item : cart.getItems()) {
                Product p = productService.getProduct(item.getProductId());
                System.out.println(item.getProductId() + " | " + p.getProductName()
                        + " | qty=" + item.getQty()
                        + " | unit=" + MoneyUtils.format(p.getPrice()));
            }
        }
        System.out.println("Coupon: "
                + (cart.getCouponCode() == null ? "(none)" : cart.getCouponCode()));
    }

    private void addItem() {
        viewProducts();
        System.out.print("Product ID: ");
        String productId = scanner.nextLine().trim();
        System.out.print("Quantity: ");
        int qty = readInt();
        cartService.addItem(sessionId, productId, qty);
        System.out.println("Added to cart.");
        viewCart();
    }

    private void updateQty() {
        viewCart();
        System.out.print("Product ID: ");
        String productId = scanner.nextLine().trim();
        System.out.print("New quantity (0 removes item): ");
        int qty = readInt();
        cartService.updateQty(sessionId, productId, qty);
        System.out.println("Cart updated.");
        viewCart();
    }

    private void removeItem() {
        viewCart();
        System.out.print("Product ID to remove: ");
        String productId = scanner.nextLine().trim();
        cartService.removeItem(sessionId, productId);
        System.out.println("Removed.");
        viewCart();
    }

    private void applyCoupon() {
        System.out.println("Available: SAVE10 (10% up to Rs. 10), FLAT8 (flat Rs. 8)");
        System.out.print("Coupon code: ");
        String code = scanner.nextLine().trim();
        cartService.applyCoupon(sessionId, code);
        System.out.println("Coupon applied: " + code.toUpperCase());
        Cart cart = cartService.getCart(sessionId);
        if (!cart.getItems().isEmpty()) {
            viewPricing();
        }
    }

    private void clearCoupon() {
        cartService.clearCoupon(sessionId);
        System.out.println("Coupon cleared.");
        viewCart();
    }

    private void viewPricing() {
        Cart cart = cartService.getCart(sessionId);
        if (cart.getItems().isEmpty()) {
            System.out.println("Cart is empty.");
            return;
        }
        CartTotal total = pricingService.calculate(cart);
        System.out.println("\n=== Pricing ===");
        System.out.println("Subtotal:  " + MoneyUtils.format(total.getSubtotal()));
        System.out.println("Discount:  " + MoneyUtils.format(total.getDiscount())
                + (total.getAppliedCouponCode() == null
                ? ""
                : " (" + total.getAppliedCouponCode() + ")"));
        System.out.println("Total:     " + MoneyUtils.format(total.getTotal()));
    }

    private void doCheckout() {
        Cart cart = cartService.getCart(sessionId);
        if (cart.getItems().isEmpty()) {
            System.out.println("Cart is empty. Add items before checkout.");
            return;
        }
        viewCart();
        viewPricing();
        System.out.print("Confirm checkout? (y/n): ");
        String confirm = scanner.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Checkout cancelled.");
            return;
        }
        CheckoutResult result = checkoutService.checkout(sessionId);
        System.out.println("\n=== Order Placed ===");
        System.out.println("Order ID: " + result.getOrderId());
        System.out.println("Paid:     " + MoneyUtils.format(result.getTotal()));
        if (result.getCouponCode() != null) {
            System.out.println("Coupon:   " + result.getCouponCode());
        }
    }

    private int readInt() {
        String line = scanner.nextLine().trim();
        try {
            return Integer.parseInt(line);
        } catch (NumberFormatException e) {
            throw new RuntimeException("Please enter a valid number");
        }
    }

    private static void seedProducts(ProductRepo repo, InventoryService inventory) {
        repo.save(new Product("p1", "Wireless Mouse",
                MoneyUtils.rupeesToPaise(29.99), "Ergonomic wireless mouse"));
        repo.save(new Product("p2", "Mechanical Keyboard",
                MoneyUtils.rupeesToPaise(89.99), "RGB mechanical keyboard"));
        repo.save(new Product("p3", "USB-C Hub",
                MoneyUtils.rupeesToPaise(45.00), "7-in-1 USB-C hub"));
        inventory.incrementStock("p1", 50);
        inventory.incrementStock("p2", 2);
        inventory.incrementStock("p3", 50);
    }

    private static void seedCoupons(CouponRepo repo) {
        repo.save(Coupon.percent(
                "SAVE10",
                10,
                MoneyUtils.rupeesToPaise(10),
                MoneyUtils.rupeesToPaise(10),
                true));
        repo.save(Coupon.flat(
                "FLAT8",
                MoneyUtils.rupeesToPaise(8),
                MoneyUtils.rupeesToPaise(10),
                true));
        repo.save(Coupon.percent(
                "EXPIRED10",
                10,
                MoneyUtils.rupeesToPaise(10),
                MoneyUtils.rupeesToPaise(10),
                false));
    }

    private static void seedUsers(UserService userService) {
        userService.register("Alice", "alice@example.com", "1111111111", "password123");
        userService.register("Bob", "bob@example.com", "2222222222", "secret");
    }
}
