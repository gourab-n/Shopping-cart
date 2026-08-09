import models.Cart;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple critical-flow + concurrency checks (no JUnit).
 * Lives under {@code src/}. Compile then:
 * {@code java -cp out CriticalFlowTest}
 */
public class CriticalFlowTest {

    private int passed;
    private int failed;

    /** Already counted by {@link #fail}; swallow in outer catch — do not count again. */
    private static final class Failure extends AssertionError {
        Failure(String message) {
            super(message);
        }
    }

    public static void main(String[] args) {
        CriticalFlowTest suite = new CriticalFlowTest();
        suite.runAll();
        System.out.println();
        System.out.println("Passed: " + suite.passed + "  Failed: " + suite.failed);
        if (suite.failed > 0) {
            System.exit(1);
        }
    }

    private void runAll() {
        testSignupLoginAndSession();
        testCartAddUpdateRemove();
        testCartIsolationAndTotalsWithCoupon();
        testCartQtyZeroAndRemoveLastItem();
        testAuthBlocksOtherUsersCart();
        testCouponDiscountMath();
        testCouponAndPricing();
        testCheckoutHappyPathAndStock();
        testCheckoutEmptyCartFails();
        testConcurrentCheckoutDoesNotOversell();
        testConcurrentIncrementAndDecrement();
        testConcurrentSameUserCartMutations();
        testLogoutInvalidatesSession();
    }

    // --- critical flows ---

    private void testSignupLoginAndSession() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("Gourab", "g@test.com", "999", "secret");
            assertTrue("signup returns session", session != null && !session.isEmpty());
            assertTrue("session validates", f.auth.validateSession(session) != null);

            f.auth.logout(session);
            assertThrows("validate after logout should fail", () -> f.auth.validateSession(session));

            assertTrue("login works", f.auth.login("g@test.com", "secret") != null);
            pass("signup / login / session");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("signup/login: " + e.getMessage());
        }
    }

    private void testCartAddUpdateRemove() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("A", "a@test.com", "1", "p");
            f.cart.addItem(session, "p1", 2);
            assertEquals("qty after add", 2, f.cart.getCart(session).getItemsByProductId().get("p1").getQty());

            f.cart.updateQty(session, "p1", 5);
            assertEquals("qty after update", 5, f.cart.getCart(session).getItemsByProductId().get("p1").getQty());

            f.cart.removeItem(session, "p1");
            assertTrue("item removed", f.cart.getCart(session).getItems().isEmpty());
            pass("cart add / update / remove");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("cart CRUD: " + e.getMessage());
        }
    }

    private void testCouponAndPricing() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("B", "b@test.com", "1", "p");
            f.cart.addItem(session, "p1", 1);
            f.cart.applyCoupon(session, "FLAT8");
            var total = f.pricing.calculate(f.cart.getCart(session));
            assertEquals("discount FLAT8", MoneyUtils.rupeesToPaise(8), total.getDiscount());
            assertEquals("coupon code", "FLAT8", total.getAppliedCouponCode());
            pass("coupon + pricing");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("coupon/pricing: " + e.getMessage());
        }
    }

    private void testCartIsolationAndTotalsWithCoupon() {
        try {
            Fixture f = Fixture.create();
            String alice = f.auth.signup("Alice", "alice@iso.com", "1", "p");
            String bob = f.auth.signup("Bob", "bob@iso.com", "2", "p");

            f.cart.addItem(alice, "p1", 2);
            f.cart.addItem(bob, "p2", 1);
            f.cart.applyCoupon(alice, "FLAT8");

            Cart aliceCart = f.cart.getCart(alice);
            Cart bobCart = f.cart.getCart(bob);

            assertTrue("alice has p1 only", aliceCart.getItemsByProductId().containsKey("p1")
                    && !aliceCart.getItemsByProductId().containsKey("p2"));
            assertTrue("bob has p2 only", bobCart.getItemsByProductId().containsKey("p2")
                    && !bobCart.getItemsByProductId().containsKey("p1"));
            assertEquals("alice coupon", "FLAT8", aliceCart.getCouponCode());
            assertTrue("bob has no coupon", bobCart.getCouponCode() == null);

            var aliceTotal = f.pricing.calculate(aliceCart);
            assertEquals("alice subtotal", MoneyUtils.rupeesToPaise(59.98), aliceTotal.getSubtotal());
            assertEquals("alice discount", MoneyUtils.rupeesToPaise(8), aliceTotal.getDiscount());
            assertEquals("alice total", MoneyUtils.rupeesToPaise(51.98), aliceTotal.getTotal());

            var bobTotal = f.pricing.calculate(bobCart);
            assertEquals("bob subtotal", MoneyUtils.rupeesToPaise(89.99), bobTotal.getSubtotal());
            assertEquals("bob no discount", MoneyUtils.rupeesToPaise(0), bobTotal.getDiscount());
            assertEquals("bob total", MoneyUtils.rupeesToPaise(89.99), bobTotal.getTotal());

            pass("cart isolation + coupon totals");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("cart isolation: " + e.getMessage());
        }
    }

    private void testCartQtyZeroAndRemoveLastItem() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("Edge", "edge@test.com", "1", "p");
            f.cart.addItem(session, "p1", 3);
            f.cart.addItem(session, "p2", 1);

            f.cart.updateQty(session, "p1", 0);
            Cart afterZero = f.cart.getCart(session);
            assertTrue("qty 0 removes p1", !afterZero.getItemsByProductId().containsKey("p1"));
            assertEquals("p2 still present", 1, afterZero.getItemsByProductId().get("p2").getQty());

            f.cart.removeItem(session, "p2");
            assertTrue("last item removed → empty", f.cart.getCart(session).getItems().isEmpty());

            assertThrows("add qty 0 should fail", () -> f.cart.addItem(session, "p1", 0));

            f.cart.addItem(session, "p1", 1);
            f.cart.applyCoupon(session, "FLAT8");
            f.cart.updateQty(session, "p1", 0);
            Cart afterClearLine = f.cart.getCart(session);
            assertTrue("empty after last line via qty 0", afterClearLine.getItems().isEmpty());
            assertEquals("coupon still attached when empty", "FLAT8", afterClearLine.getCouponCode());

            pass("qty 0 + remove last item edges");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("cart edges: " + e.getMessage());
        }
    }

    private void testAuthBlocksOtherUsersCart() {
        try {
            Fixture f = Fixture.create();
            String alice = f.auth.signup("Alice", "alice@auth.com", "1", "p");
            String bob = f.auth.signup("Bob", "bob@auth.com", "2", "p");

            f.cart.addItem(alice, "p1", 5);
            f.cart.applyCoupon(alice, "SAVE10");

            Cart bobView = f.cart.getCart(bob);
            assertTrue("bob does not see alice items", bobView.getItems().isEmpty());
            assertTrue("bob does not see alice coupon", bobView.getCouponCode() == null);

            f.cart.addItem(bob, "p2", 1);
            assertEquals("alice still has qty 5", 5,
                    f.cart.getCart(alice).getItemsByProductId().get("p1").getQty());
            assertTrue("alice still has no p2",
                    !f.cart.getCart(alice).getItemsByProductId().containsKey("p2"));

            f.auth.logout(alice);
            assertThrows("logged-out session should not get cart", () -> f.cart.getCart(alice));
            assertThrows("logged-out session should not mutate cart", () -> f.cart.addItem(alice, "p1", 1));

            assertEquals("bob cart intact", 1,
                    f.cart.getCart(bob).getItemsByProductId().get("p2").getQty());

            assertThrows("bogus session should fail", () -> f.cart.getCart("not-a-real-session"));

            pass("auth blocks other users / invalid sessions");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("auth cart gate: " + e.getMessage());
        }
    }

    private void testCouponDiscountMath() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("Math", "math@test.com", "1", "p");

            f.cart.addItem(session, "p1", 1);
            f.cart.applyCoupon(session, "FLAT8");
            var flat = f.pricing.calculate(f.cart.getCart(session));
            assertEquals("FLAT subtotal", MoneyUtils.rupeesToPaise(29.99), flat.getSubtotal());
            assertEquals("FLAT discount", MoneyUtils.rupeesToPaise(8), flat.getDiscount());
            assertEquals("FLAT total", MoneyUtils.rupeesToPaise(21.99), flat.getTotal());

            f.cart.clearCart(session);
            f.cart.addItem(session, "p_cheap", 1);
            f.cart.applyCoupon(session, "FLAT8");
            assertThrows("FLAT8 below min subtotal should fail at pricing",
                    () -> f.pricing.calculate(f.cart.getCart(session)));

            f.cart.clearCart(session);
            f.cart.clearCoupon(session);
            f.cart.addItem(session, "p1", 1);
            f.cart.applyCoupon(session, "SAVE10");
            var pctSmall = f.pricing.calculate(f.cart.getCart(session));
            assertEquals("SAVE10 small discount", MoneyUtils.rupeesToPaise(2.99), pctSmall.getDiscount());
            assertEquals("SAVE10 small total", MoneyUtils.rupeesToPaise(27.00), pctSmall.getTotal());

            f.cart.clearCart(session);
            f.cart.addItem(session, "p1", 1);
            f.cart.addItem(session, "p2", 1);
            f.cart.applyCoupon(session, "SAVE10");
            var pctCap = f.pricing.calculate(f.cart.getCart(session));
            assertEquals("SAVE10 capped subtotal", MoneyUtils.rupeesToPaise(119.98), pctCap.getSubtotal());
            assertEquals("SAVE10 max discount", MoneyUtils.rupeesToPaise(10), pctCap.getDiscount());
            assertEquals("SAVE10 capped total", MoneyUtils.rupeesToPaise(109.98), pctCap.getTotal());

            f.cart.clearCart(session);
            f.cart.clearCoupon(session);
            f.cart.addItem(session, "p_cheap", 1);
            f.cart.applyCoupon(session, "FLAT_BIG");
            var flatCap = f.pricing.calculate(f.cart.getCart(session));
            assertEquals("flat capped at subtotal", MoneyUtils.rupeesToPaise(5), flatCap.getDiscount());
            assertEquals("total zero when flat >= subtotal", MoneyUtils.rupeesToPaise(0), flatCap.getTotal());

            assertThrows("inactive coupon should be rejected",
                    () -> f.cart.applyCoupon(session, "EXPIRED10"));

            f.cart.clearCart(session);
            f.cart.addItem(session, "p1", 1);
            f.cart.applyCoupon(session, "FLAT8");
            f.cart.clearCoupon(session);
            var cleared = f.pricing.calculate(f.cart.getCart(session));
            assertTrue("cleared coupon code", cleared.getAppliedCouponCode() == null);
            assertEquals("cleared discount 0", MoneyUtils.rupeesToPaise(0), cleared.getDiscount());

            pass("coupon / discount math");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("coupon math: " + e.getMessage());
        }
    }

    private void testCheckoutHappyPathAndStock() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("C", "c@test.com", "1", "p");
            int before = f.inventory.getStock("p2");
            f.cart.addItem(session, "p2", 1);
            CheckoutResult result = f.checkout.checkout(session);
            assertTrue("order id present", result.getOrderId() != null);
            assertEquals("stock decremented", before - 1, f.inventory.getStock("p2"));
            assertTrue("cart cleared", f.cart.getCart(session).getItems().isEmpty());
            pass("checkout happy path + stock");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("checkout happy: " + e.getMessage());
        }
    }

    private void testCheckoutEmptyCartFails() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("D", "d@test.com", "1", "p");
            assertThrows("empty checkout should throw", () -> f.checkout.checkout(session));
            pass("empty cart checkout rejected");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("empty checkout: " + e.getMessage());
        }
    }

    // --- concurrency ---

    private void testConcurrentCheckoutDoesNotOversell() {
        try {
            Fixture f = Fixture.create();
            f.inventory.incrementStock("limited", 1);
            f.products.save(new Product("limited", "Limited", MoneyUtils.rupeesToPaise(10), "one left"));

            String s1 = f.auth.signup("U1", "u1@test.com", "1", "p");
            String s2 = f.auth.signup("U2", "u2@test.com", "2", "p");
            f.cart.addItem(s1, "limited", 1);
            f.cart.addItem(s2, "limited", 1);

            AtomicInteger successes = new AtomicInteger();
            AtomicInteger failures = new AtomicInteger();
            CountDownLatch start = new CountDownLatch(1);

            Thread t1 = new Thread(() -> {
                await(start);
                try {
                    f.checkout.checkout(s1);
                    successes.incrementAndGet();
                } catch (RuntimeException e) {
                    failures.incrementAndGet();
                }
            });
            Thread t2 = new Thread(() -> {
                await(start);
                try {
                    f.checkout.checkout(s2);
                    successes.incrementAndGet();
                } catch (RuntimeException e) {
                    failures.incrementAndGet();
                }
            });

            t1.start();
            t2.start();
            start.countDown();
            t1.join(5000);
            t2.join(5000);

            assertEquals("exactly one checkout succeeds", 1, successes.get());
            assertEquals("other checkout fails", 1, failures.get());
            assertEquals("stock not negative / oversold", 0, f.inventory.getStock("limited"));
            pass("concurrent checkout does not oversell");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | Exception e) {
            recordFail("concurrent checkout: " + e.getMessage());
        }
    }

    private void testConcurrentIncrementAndDecrement() {
        try {
            Fixture f = Fixture.create();
            int threads = 10;
            int perThread = 100;

            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch startInc = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    await(startInc);
                    for (int n = 0; n < perThread; n++) {
                        f.inventory.incrementStock("race", 1);
                    }
                }));
            }
            startInc.countDown();
            for (Future<?> fut : futures) {
                fut.get(10, TimeUnit.SECONDS);
            }
            assertEquals("parallel increments exact", threads * perThread, f.inventory.getStock("race"));

            CountDownLatch startDec = new CountDownLatch(1);
            futures.clear();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    await(startDec);
                    for (int n = 0; n < perThread; n++) {
                        f.inventory.decrement("race", 1);
                    }
                }));
            }
            startDec.countDown();
            for (Future<?> fut : futures) {
                fut.get(10, TimeUnit.SECONDS);
            }
            pool.shutdown();
            pool.awaitTermination(5, TimeUnit.SECONDS);

            assertEquals("parallel decrements exact", 0, f.inventory.getStock("race"));
            pass("concurrent increment/decrement exact totals");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | Exception e) {
            recordFail("concurrent inc/dec: " + e.getMessage());
        }
    }

    private void testConcurrentSameUserCartMutations() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("CartRace", "cartrace@test.com", "1", "p");
            f.cart.addItem(session, "p1", 1);

            int threads = 10;
            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    await(start);
                    f.cart.addItem(session, "p1", 1);
                }));
            }
            start.countDown();
            for (Future<?> fut : futures) {
                fut.get(5, TimeUnit.SECONDS);
            }
            pool.shutdown();

            int qty = f.cart.getCart(session).getItemsByProductId().get("p1").getQty();
            assertEquals("all adds applied under cart lock", 1 + threads, qty);
            pass("concurrent same-user cart adds");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | Exception e) {
            recordFail("concurrent cart: " + e.getMessage());
        }
    }

    private void testLogoutInvalidatesSession() {
        try {
            Fixture f = Fixture.create();
            String session = f.auth.signup("E", "e@test.com", "1", "p");
            f.cart.addItem(session, "p1", 1);
            f.auth.logout(session);
            assertThrows("cart after logout should fail", () -> f.cart.getCart(session));
            pass("cart gated by session after logout");
        } catch (Failure e) {
            // already recorded
        } catch (AssertionError | RuntimeException e) {
            recordFail("logout gate: " + e.getMessage());
        }
    }

    // --- helpers ---

    private void pass(String name) {
        passed++;
        System.out.println("[PASS] " + name);
    }

    private void recordFail(String msg) {
        failed++;
        System.out.println("[FAIL] " + msg);
    }

    private void fail(String msg) {
        recordFail(msg);
        throw new Failure(msg);
    }

    private static void assertTrue(String msg, boolean cond) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertEquals(String msg, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(msg + " expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertEquals(String msg, int expected, int actual) {
        if (expected != actual) {
            throw new AssertionError(msg + " expected=" + expected + " actual=" + actual);
        }
    }

    private void assertThrows(String msg, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException expected) {
            return;
        }
        fail(msg);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new RuntimeException("start latch timeout");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    /** Fresh wired graph + seed data per test. */
    private static final class Fixture {
        final ProductRepo products;
        final InventoryService inventory;
        final AuthService auth;
        final CartService cart;
        final PricingService pricing;
        final CheckoutService checkout;

        private Fixture(ProductRepo products, InventoryService inventory, AuthService auth,
                        CartService cart, PricingService pricing, CheckoutService checkout) {
            this.products = products;
            this.inventory = inventory;
            this.auth = auth;
            this.cart = cart;
            this.pricing = pricing;
            this.checkout = checkout;
        }

        static Fixture create() {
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

            productRepo.save(new Product("p1", "Wireless Mouse",
                    MoneyUtils.rupeesToPaise(29.99), "mouse"));
            productRepo.save(new Product("p2", "Keyboard",
                    MoneyUtils.rupeesToPaise(89.99), "keyboard"));
            productRepo.save(new Product("p_cheap", "Cable",
                    MoneyUtils.rupeesToPaise(5.00), "cheap"));
            inventoryService.incrementStock("p1", 50);
            inventoryService.incrementStock("p2", 2);
            inventoryService.incrementStock("p_cheap", 100);

            couponRepo.save(Coupon.flat(
                    "FLAT8",
                    MoneyUtils.rupeesToPaise(8),
                    MoneyUtils.rupeesToPaise(10),
                    true));
            couponRepo.save(Coupon.percent(
                    "SAVE10",
                    10,
                    MoneyUtils.rupeesToPaise(10),
                    MoneyUtils.rupeesToPaise(10),
                    true));
            couponRepo.save(Coupon.percent(
                    "EXPIRED10",
                    10,
                    MoneyUtils.rupeesToPaise(10),
                    MoneyUtils.rupeesToPaise(10),
                    false));
            couponRepo.save(Coupon.flat(
                    "FLAT_BIG",
                    MoneyUtils.rupeesToPaise(100),
                    MoneyUtils.rupeesToPaise(0),
                    true));

            return new Fixture(productRepo, inventoryService, authService,
                    cartService, pricingService, checkoutService);
        }
    }
}
