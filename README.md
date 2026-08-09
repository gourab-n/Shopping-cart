# Shopping Cart ? System Design & Class Reference (Java)

A simple online store built in **plain Java** with a `main` method and **in-memory data structures** (`HashMap`, `ArrayList`). No framework, no database.

**Features:**

- Product catalogue (list and get details)
- Per-user shopping cart (add, update quantity, remove items)
- Session-based authentication (signup / login) that gates access to a user's cart
- Pricing logic with flat or percent coupons
- Checkout that validates everything, decrements inventory, and clears the cart

All money is **INR**, stored as **`BigInteger`** in **paise** with **scale 2** (e.g. `1999` = ₹19.99). Never use `double` for prices.

---

## Table of contents

1. [Architecture overview](#architecture-overview)
2. [Class diagram](#class-diagram)
3. [Money convention](#money-convention)
4. [Models](#models)
5. [Repository layer](#repository-layer)
6. [Service layer](#service-layer)
7. [Main method demo flow](#main-method-demo-flow)
8. [Sequence diagrams](#sequence-diagrams)
9. [Coupon rules](#coupon-rules)
10. [Project structure](#project-structure)
11. [How to run](#how-to-run)

---

## Architecture overview

```
???????????????????????????????????????????
?           Main (demo / entry point)      ?
?   wires repos ? services ? runs flow    ?
???????????????????????????????????????????
                   ?
???????????????????????????????????????????
?              Service Layer               ?
?  Auth ? Product ? Cart ? Pricing ?     ?
?  Coupon ? Inventory ? Checkout           ?
???????????????????????????????????????????
                   ?
???????????????????????????????????????????
?    Repository Interfaces + InMemory*     ?
?    HashMap ? ArrayList backing stores     ?
???????????????????????????????????????????
                   ?
???????????????????????????????????????????
?              Models               ?
?  Product ? User ? Cart ? Coupon ? ...    ?
???????????????????????????????????????????
```

**Design principles:**

| Principle | How it's applied |
|-----------|------------------|
| Cart is data-only | No `calculateAmount()` on `Cart`; pricing lives in `PricingService` |
| One cart per user | `Cart.userId` + `CartRepo.findByUserId()` |
| Auth gates cart | `CartService` / `CheckoutService` take `sessionId` and call `AuthService.validateSession()` |
| Correct money math | All amounts are `BigInteger` paise (INR); helpers in `MoneyUtils` |
| Swappable storage | Every repo has an interface + `InMemory*` implementation |

---

## Class diagram

### Full system diagram

```mermaid
classDiagram
    direction TB

    class Product {
        +String productId
        +String productName
        +BigInteger price
        +String description
    }

    class User {
        +String userId
        +String name
        +String email
        +String phone
        +String passwordHash
    }

    class CartItem {
        +String productId
        +int qty
    }

    class Cart {
        +String userId
        +List~CartItem~ items
        +String couponCode
    }

    class CouponType {
        <<enumeration>>
        FLAT
        PERCENT
    }

    class Coupon {
        +String couponCode
        +CouponType type
        +BigInteger minSubtotal
        +boolean isActive
        +BigInteger flatAmount
        +int percent
        +BigInteger maxDiscount
    }

    class Session {
        +String sessionId
        +String userId
        +LocalDateTime expiry
    }

    class CartTotal {
        +BigInteger subtotal
        +BigInteger discount
        +BigInteger total
        +String appliedCouponCode
    }

    class CheckoutResult {
        +String orderId
        +String userId
        +List~CartItem~ items
        +BigInteger subtotal
        +BigInteger discount
        +BigInteger total
        +String couponCode
        +LocalDateTime checkedOutAt
    }

    class ProductRepo {
        <<interface>>
        +findAll() List~Product~
        +findById(id) Product
        +save(product) Product
    }

    class UserRepo {
        <<interface>>
        +findById(id) User
        +findByEmail(email) User
        +save(user) User
    }

    class InventoryRepo {
        <<interface>>
        +getQty(productId) int
        +setQty(productId, qty) void
        +decrement(productId, qty) void
    }

    class CartRepo {
        <<interface>>
        +findByUserId(userId) Cart
        +save(cart) Cart
    }

    class CouponRepo {
        <<interface>>
        +findByCode(code) Coupon
        +save(coupon) Coupon
    }

    class AuthRepo {
        <<interface>>
        +save(session) Session
        +findBySessionId(id) Session
        +delete(sessionId) void
    }

    class ProductService {
        +listProducts() List~Product~
        +getProduct(id) Product
    }

    class InventoryService {
        +getStock(id) int
        +hasStock(id, qty) boolean
        +assertStock(id, qty) void
    }

    class UserService {
        +register(...) User
        +getUser(id) User
        +getUserByEmail(email) User
        +verifyPassword(user, pw) boolean
    }

    class AuthService {
        +signup(...) String sessionId
        +login(...) String sessionId
        +validateSession(id) String userId
        +logout(id) void
    }

    class CartService {
        +getCart(sessionId) Cart
        +addItem(sessionId, productId, qty) Cart
        +updateQty(sessionId, productId, qty) Cart
        +removeItem(sessionId, productId) Cart
        +applyCoupon(sessionId, code) Cart
        +clearCart(sessionId) Cart
    }

    class CouponService {
        +getCoupon(code) Coupon
        +computeDiscount(coupon, subtotal) BigInteger
    }

    class PricingService {
        +calculate(cart) CartTotal
    }

    class CheckoutService {
        +checkout(sessionId) CheckoutResult
    }

    class Main {
        +main(args) void
    }

    Coupon --> CouponType
    Cart "1" --> "*" CartItem
    CartItem ..> Product
    Main --> AuthService
    Main --> ProductService
    Main --> CartService
    Main --> PricingService
    Main --> CheckoutService

    ProductService --> ProductRepo
    InventoryService --> InventoryRepo
    UserService --> UserRepo
    AuthService --> AuthRepo
    AuthService --> UserService
    CartService --> CartRepo
    CartService --> AuthService
    CartService --> ProductService
    CartService --> InventoryService
    CheckoutService --> AuthService
    CheckoutService --> CartService
    CheckoutService --> PricingService
    CouponService --> CouponRepo
    PricingService --> ProductRepo
    PricingService --> CouponService
    CheckoutService --> ProductRepo
    CheckoutService --> InventoryRepo
```

---

## Money convention

Currency is **INR**. All prices, subtotals, discounts, and totals use **`BigInteger`** in **paise** (smallest unit) with **scale 2** (`1` rupee = `100` paise):

| Stored value (paise) | Display (INR) |
|----------------------|---------------|
| `1999` | ₹19.99 |
| `5000` | ₹50.00 |
| `8` | ₹0.08 |

### MoneyUtils

```java
package util;

import java.math.BigInteger;

public final class MoneyUtils {

    private MoneyUtils() {}

    /** Convert rupees (e.g. 19.99) to paise (1999). */
    public static BigInteger rupeesToPaise(double amount) {
        return BigInteger.valueOf(Math.round(amount * 100));
    }

    /** Calculate percent of a BigInteger amount. */
    public static BigInteger percentOf(BigInteger amount, int percent) {
        return amount.multiply(BigInteger.valueOf(percent))
                     .divide(BigInteger.valueOf(100));
    }

    /** Subtract with floor at zero. */
    public static BigInteger subtract(BigInteger a, BigInteger b) {
        BigInteger result = a.subtract(b);
        return result.signum() < 0 ? BigInteger.ZERO : result;
    }

    /** Format paise for console output (e.g. 1999 → "19.99"). */
    public static String format(BigInteger paise) {
        long value = paise.longValue();
        return String.format("%d.%02d", value / 100, Math.abs(value % 100));
    }
}
```

---

## Models

### Product

| Field | Type | Description |
|-------|------|-------------|
| `productId` | `String` | Unique identifier |
| `productName` | `String` | Display name |
| `price` | `BigInteger` | Unit price in paise (INR, scale 2) |
| `description` | `String` | Product description |

```java
package models;

import java.math.BigInteger;

public class Product {
    private String productId;
    private String productName;
    private BigInteger price;
    private String description;

    public Product(String productId, String productName,
                   BigInteger price, String description) {
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.description = description;
    }

    // Getters and setters
    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigInteger getPrice() { return price; }
    public String getDescription() { return description; }
}
```

---

### User

| Field | Type | Description |
|-------|------|-------------|
| `userId` | `String` | Unique identifier |
| `name` | `String` | Full name |
| `email` | `String` | Unique login email |
| `phone` | `String` | Contact number |
| `passwordHash` | `String` | Hashed password (never store raw) |

```java
package models;

public class User {
    private String userId;
    private String name;
    private String email;
    private String phone;
    private String passwordHash;

    public User(String userId, String name, String email,
                String phone, String passwordHash) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
    }

    public String getUserId() { return userId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
}
```

---

### CartItem

| Field | Type | Description |
|-------|------|-------------|
| `productId` | `String` | Reference to `Product.productId` |
| `qty` | `int` | Quantity; must be **> 0** while in cart |

```java
package models;

public class CartItem {
    private String productId;
    private int qty;

    public CartItem(String productId, int qty) {
        this.productId = productId;
        this.qty = qty;
    }

    public String getProductId() { return productId; }
    public int getQty() { return qty; }
    public void setQty(int qty) { this.qty = qty; }
}
```

---

### Cart

| Field | Type | Description |
|-------|------|-------------|
| `userId` | `String` | Owner of this cart |
| `items` | `List<CartItem>` | Line items |
| `couponCode` | `String` | Optional applied coupon (nullable) |

**Rules:**
- One cart per user, created empty on first access
- Same `productId` merges quantities on add
- `qty <= 0` on update removes the line item
- Cleared after successful checkout

```java
package models;

import java.util.ArrayList;
import java.util.List;

public class Cart {
    private String userId;
    private List<CartItem> items;
    private String couponCode;

    public Cart(String userId) {
        this.userId = userId;
        this.items = new ArrayList<>();
    }

    public String getUserId() { return userId; }
    public List<CartItem> getItems() { return items; }
    public String getCouponCode() { return couponCode; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
}
```

---

### CouponType (`enums`)

```java
package enums;

public enum CouponType {
    FLAT,
    PERCENT
}
```

A coupon is **either** flat **or** percent ? never both. Cart amount does not switch discount type.

### Coupon

| Field | Type | Description |
|-------|------|-------------|
| `couponCode` | `String` | Unique code (e.g. `SAVE10`, `FLAT8`) |
| `type` | `CouponType` | `FLAT` or `PERCENT` |
| `minSubtotal` | `BigInteger` | Minimum subtotal to use coupon (eligibility only) |
| `isActive` | `boolean` | Inactive coupons are rejected |
| `flatAmount` | `BigInteger` | Fixed discount in paise — used when `type == FLAT` |
| `percent` | `int` | Percent off ? used when `type == PERCENT` |
| `maxDiscount` | `BigInteger` | Optional cap for percent coupons (`null` = no cap) |

Use factory methods so each coupon only sets fields for its type:

```java
package models;

import enums.CouponType;
import java.math.BigInteger;

public class Coupon {
    private final String couponCode;
    private final CouponType type;
    private final BigInteger minSubtotal;
    private final boolean isActive;
    private final BigInteger flatAmount;
    private final int percent;
    private final BigInteger maxDiscount;

    private Coupon(String couponCode, CouponType type, BigInteger minSubtotal,
                   boolean isActive, BigInteger flatAmount, int percent,
                   BigInteger maxDiscount) {
        this.couponCode = couponCode;
        this.type = type;
        this.minSubtotal = minSubtotal;
        this.isActive = isActive;
        this.flatAmount = flatAmount;
        this.percent = percent;
        this.maxDiscount = maxDiscount;
    }

    public static Coupon flat(String couponCode, BigInteger flatAmount,
                              BigInteger minSubtotal, boolean isActive) {
        return new Coupon(couponCode, CouponType.FLAT, minSubtotal, isActive,
                flatAmount, 0, null);
    }

    public static Coupon percent(String couponCode, int percent,
                                 BigInteger maxDiscount, BigInteger minSubtotal,
                                 boolean isActive) {
        return new Coupon(couponCode, CouponType.PERCENT, minSubtotal, isActive,
                null, percent, maxDiscount);
    }

    public String getCouponCode() { return couponCode; }
    public CouponType getType() { return type; }
    public BigInteger getMinSubtotal() { return minSubtotal; }
    public boolean isActive() { return isActive; }
    public BigInteger getFlatAmount() { return flatAmount; }
    public int getPercent() { return percent; }
    public BigInteger getMaxDiscount() { return maxDiscount; }
}
```

---

### Session

| Field | Type | Description |
|-------|------|-------------|
| `sessionId` | `String` | Token returned on login/signup |
| `userId` | `String` | Associated user |
| `expiry` | `LocalDateTime` | Session expiration (24 hours) |

```java
package models;

import java.time.LocalDateTime;

public class Session {
    private String sessionId;
    private String userId;
    private LocalDateTime expiry;

    public Session(String sessionId, String userId, LocalDateTime expiry) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.expiry = expiry;
    }

    public String getSessionId() { return sessionId; }
    public String getUserId() { return userId; }
    public LocalDateTime getExpiry() { return expiry; }
}
```

---

### CartTotal (DTO)

| Field | Type | Description |
|-------|------|-------------|
| `subtotal` | `BigInteger` | Sum before discount |
| `discount` | `BigInteger` | Coupon discount |
| `total` | `BigInteger` | Final amount |
| `appliedCouponCode` | `String` | Nullable |

```java
package models;

import java.math.BigInteger;

public class CartTotal {
    private BigInteger subtotal;
    private BigInteger discount;
    private BigInteger total;
    private String appliedCouponCode;

    public CartTotal(BigInteger subtotal, BigInteger discount,
                     BigInteger total, String appliedCouponCode) {
        this.subtotal = subtotal;
        this.discount = discount;
        this.total = total;
        this.appliedCouponCode = appliedCouponCode;
    }

    public BigInteger getSubtotal() { return subtotal; }
    public BigInteger getDiscount() { return discount; }
    public BigInteger getTotal() { return total; }
    public String getAppliedCouponCode() { return appliedCouponCode; }
}
```

---

### CheckoutResult (DTO)

| Field | Type | Description |
|-------|------|-------------|
| `orderId` | `String` | Generated UUID |
| `userId` | `String` | Who checked out |
| `items` | `List<CartItem>` | Snapshot of purchased items |
| `subtotal` | `BigInteger` | Pre-discount total |
| `discount` | `BigInteger` | Discount applied |
| `total` | `BigInteger` | Final amount |
| `couponCode` | `String` | Nullable |
| `checkedOutAt` | `LocalDateTime` | Timestamp |

```java
package models;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;

public class CheckoutResult {
    private String orderId;
    private String userId;
    private List<CartItem> items;
    private BigInteger subtotal;
    private BigInteger discount;
    private BigInteger total;
    private String couponCode;
    private LocalDateTime checkedOutAt;

    // Constructor + getters
}
```

---

## Repository layer

Every repository has a **Java interface** and an **`InMemory*`** class backed by `HashMap` or `ArrayList`.

### ProductRepo

```java
package repository.product;

import models.Product;
import java.util.List;
import java.util.Optional;

public interface ProductRepo {
    List<Product> findAll();
    Optional<Product> findById(String productId);
    Product save(Product product);
}
```

```java
package repository.product;

import models.Product;
import java.util.*;

public class InMemoryProductRepo implements ProductRepo {
    private final Map<String, Product> products = new HashMap<>();

    @Override
    public List<Product> findAll() {
        return new ArrayList<>(products.values());
    }

    @Override
    public Optional<Product> findById(String productId) {
        return Optional.ofNullable(products.get(productId));
    }

    @Override
    public Product save(Product product) {
        products.put(product.getProductId(), product);
        return product;
    }
}
```

---

### UserRepo

```java
package repository.user;

import models.User;
import java.util.Optional;

public interface UserRepo {
    Optional<User> findById(String userId);
    Optional<User> findByEmail(String email);
    User save(User user);
}
```

```java
package repository.user;

import models.User;
import java.util.*;

public class InMemoryUserRepo implements UserRepo {
    private final Map<String, User> users = new HashMap<>();

    @Override
    public Optional<User> findById(String userId) {
        return Optional.ofNullable(users.get(userId));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return users.values().stream()
            .filter(u -> u.getEmail().equalsIgnoreCase(email))
            .findFirst();
    }

    @Override
    public User save(User user) {
        users.put(user.getUserId(), user);
        return user;
    }
}
```

---

### InventoryRepo

```java
package repository.inventory;

public interface InventoryRepo {
    int getQty(String productId);
    void setQty(String productId, int qty);
    void decrement(String productId, int qty);
}
```

```java
package repository.inventory;

import java.util.*;

public class InMemoryInventoryRepo implements InventoryRepo {
    private final Map<String, Integer> stock = new HashMap<>();

    @Override
    public int getQty(String productId) {
        return stock.getOrDefault(productId, 0);
    }

    @Override
    public void setQty(String productId, int qty) {
        stock.put(productId, qty);
    }

    @Override
    public void decrement(String productId, int qty) {
        int current = getQty(productId);
        if (current < qty) {
            throw new RuntimeException("Insufficient stock for " + productId);
        }
        stock.put(productId, current - qty);
    }
}
```

---

### CartRepo

```java
package repository.cart;

import models.Cart;
import java.util.Optional;

public interface CartRepo {
    Optional<Cart> findByUserId(String userId);
    Cart save(Cart cart);
}
```

```java
package repository.cart;

import models.Cart;
import java.util.*;

public class InMemoryCartRepo implements CartRepo {
    private final Map<String, Cart> carts = new HashMap<>();

    @Override
    public Optional<Cart> findByUserId(String userId) {
        return Optional.ofNullable(carts.get(userId));
    }

    @Override
    public Cart save(Cart cart) {
        carts.put(cart.getUserId(), cart);
        return cart;
    }
}
```

---

### CouponRepo

```java
package repository.coupon;

import models.Coupon;
import java.util.Optional;

public interface CouponRepo {
    Optional<Coupon> findByCode(String code);
    Coupon save(Coupon coupon);
}
```

```java
package repository.coupon;

import models.Coupon;
import java.util.*;

public class InMemoryCouponRepo implements CouponRepo {
    private final Map<String, Coupon> coupons = new HashMap<>();

    @Override
    public Optional<Coupon> findByCode(String code) {
        return Optional.ofNullable(coupons.get(code.toUpperCase()));
    }

    @Override
    public Coupon save(Coupon coupon) {
        coupons.put(coupon.getCouponCode().toUpperCase(), coupon);
        return coupon;
    }
}
```

---

### AuthRepo

```java
package repository.auth;

import models.Session;
import java.util.Optional;

public interface AuthRepo {
    Session save(Session session);
    Optional<Session> findBySessionId(String sessionId);
    void delete(String sessionId);
}
```

```java
package repository.auth;

import models.Session;
import java.util.*;

public class InMemoryAuthRepo implements AuthRepo {
    private final Map<String, Session> sessions = new HashMap<>();

    @Override
    public Session save(Session session) {
        sessions.put(session.getSessionId(), session);
        return session;
    }

    @Override
    public Optional<Session> findBySessionId(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    @Override
    public void delete(String sessionId) {
        sessions.remove(sessionId);
    }
}
```

---

## Service layer

### ProductService

```java
package service.product;

import models.Product;
import repository.product.ProductRepo;
import java.util.List;

public class ProductService {
    private final ProductRepo productRepo;

    public ProductService(ProductRepo productRepo) {
        this.productRepo = productRepo;
    }

    public List<Product> listProducts() {
        return productRepo.findAll();
    }

    public Product getProduct(String productId) {
        return productRepo.findById(productId)
            .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
    }
}
```

---

### InventoryService

```java
package service.inventory;

import repository.inventory.InventoryRepo;

public class InventoryService {
    private final InventoryRepo inventoryRepo;

    public InventoryService(InventoryRepo inventoryRepo) {
        this.inventoryRepo = inventoryRepo;
    }

    public int getStock(String productId) {
        return inventoryRepo.getQty(productId);
    }

    public boolean hasStock(String productId, int qty) {
        return inventoryRepo.getQty(productId) >= qty;
    }

    public void assertStock(String productId, int qty) {
        if (!hasStock(productId, qty)) {
            throw new RuntimeException("Insufficient stock for " + productId);
        }
    }
}
```

---

### UserService

```java
package service.user;

import models.User;
import repository.user.UserRepo;
import java.util.UUID;

public class UserService {
    private final UserRepo userRepo;

    public UserService(UserRepo userRepo) {
        this.userRepo = userRepo;
    }

    public User register(String name, String email, String phone, String password) {
        if (userRepo.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email already registered");
        }
        String hash = hashPassword(password); // use MessageDigest or BCrypt
        User user = new User(UUID.randomUUID().toString(), name, email, phone, hash);
        return userRepo.save(user);
    }

    public User getUserByEmail(String email) {
        return userRepo.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("Invalid email or password"));
    }

    public boolean verifyPassword(User user, String password) {
        return hashPassword(password).equals(user.getPasswordHash());
    }

    private String hashPassword(String password) {
        // Simplified for demo ? use BCrypt in production
        return String.valueOf(password.hashCode());
    }
}
```

---

### AuthService

```java
package service.auth;

import models.Session;
import repository.auth.AuthRepo;
import service.user.UserService;
import java.time.LocalDateTime;
import java.util.UUID;

public class AuthService {
    private static final int SESSION_HOURS = 24;
    private final AuthRepo authRepo;
    private final UserService userService;

    public AuthService(AuthRepo authRepo, UserService userService) {
        this.authRepo = authRepo;
        this.userService = userService;
    }

    public String signup(String name, String email, String phone, String password) {
        var user = userService.register(name, email, phone, password);
        return createSession(user.getUserId());
    }

    public String login(String email, String password) {
        var user = userService.getUserByEmail(email);
        if (!userService.verifyPassword(user, password)) {
            throw new RuntimeException("Invalid email or password");
        }
        return createSession(user.getUserId());
    }

    public String validateSession(String sessionId) {
        Session session = authRepo.findBySessionId(sessionId)
            .orElseThrow(() -> new RuntimeException("Invalid session"));
        if (session.getExpiry().isBefore(LocalDateTime.now())) {
            authRepo.delete(sessionId);
            throw new RuntimeException("Session expired");
        }
        return session.getUserId();
    }

    private String createSession(String userId) {
        String sessionId = UUID.randomUUID().toString();
        Session session = new Session(sessionId, userId,
            LocalDateTime.now().plusHours(SESSION_HOURS));
        authRepo.save(session);
        return sessionId;
    }
}
```

---

### CartService

```java
package service.cart;

import models.Cart;
import models.CartItem;
import repository.cart.CartRepo;
import service.inventory.InventoryService;
import service.product.ProductService;

public class CartService {
    private final CartRepo cartRepo;
    private final ProductService productService;
    private final InventoryService inventoryService;

    public CartService(CartRepo cartRepo, ProductService productService,
                       InventoryService inventoryService) {
        this.cartRepo = cartRepo;
        this.productService = productService;
        this.inventoryService = inventoryService;
    }

    public Cart getCart(String userId) {
        return cartRepo.findByUserId(userId)
            .orElseGet(() -> cartRepo.save(new Cart(userId)));
    }

    public Cart addItem(String sessionId, String productId, int qty) {
        if (qty <= 0) throw new RuntimeException("Quantity must be > 0");
        productService.getProduct(productId);
        inventoryService.assertStock(productId, qty);

        Cart cart = getCart(userId);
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
        Cart cart = getCart(userId);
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
        Cart cart = getCart(userId);
        cart.getItems().removeIf(i -> i.getProductId().equals(productId));
        return cartRepo.save(cart);
    }

    public Cart applyCoupon(String sessionId, String couponCode) {
        Cart cart = getCart(userId);
        cart.setCouponCode(couponCode.toUpperCase());
        return cartRepo.save(cart);
    }

    public Cart clearCart(String sessionId) {
        Cart cart = getCart(userId);
        cart.getItems().clear();
        cart.setCouponCode(null);
        return cartRepo.save(cart);
    }
}
```

---

### CouponService

```java
package service.coupon;

import models.Coupon;
import repository.coupon.CouponRepo;
import util.MoneyUtils;
import java.math.BigInteger;

public class CouponService {
    private final CouponRepo couponRepo;

    public CouponService(CouponRepo couponRepo) {
        this.couponRepo = couponRepo;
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

        switch (coupon.getType()) {
            case FLAT:
                return coupon.getFlatAmount();
            case PERCENT:
                BigInteger raw = MoneyUtils.percentOf(subtotal, coupon.getPercent());
                if (coupon.getMaxDiscount() != null
                        && raw.compareTo(coupon.getMaxDiscount()) > 0) {
                    return coupon.getMaxDiscount();
                }
                return raw;
            default:
                throw new RuntimeException("Unknown coupon type: " + coupon.getType());
        }
    }
}
```

---

### PricingService

```java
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
```

---

### CheckoutService

```java
package service.checkout;

import models.Cart;
import models.CartItem;
import models.CartTotal;
import models.CheckoutResult;
import repository.inventory.InventoryRepo;
import repository.product.ProductRepo;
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

    public CheckoutService(CartService cartService, PricingService pricingService,
                           ProductRepo productRepo, InventoryRepo inventoryRepo) {
        this.cartService = cartService;
        this.pricingService = pricingService;
        this.productRepo = productRepo;
        this.inventoryRepo = inventoryRepo;
    }

    public CheckoutResult checkout(String userId) {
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
```

---

## Main method demo flow

`Main` wires all repos and services, seeds data, and runs a demo session in the console.

```java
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

public class Main {

    public static void main(String[] args) {
        // --- Wire repositories ---
        ProductRepo productRepo = new InMemoryProductRepo();
        UserRepo userRepo = new InMemoryUserRepo();
        InventoryRepo inventoryRepo = new InMemoryInventoryRepo();
        CartRepo cartRepo = new InMemoryCartRepo();
        CouponRepo couponRepo = new InMemoryCouponRepo();
        AuthRepo authRepo = new InMemoryAuthRepo();

        // --- Wire services ---
        ProductService productService = new ProductService(productRepo);
        InventoryService inventoryService = new InventoryService(inventoryRepo);
        UserService userService = new UserService(userRepo);
        AuthService authService = new AuthService(authRepo, userService);
        CouponService couponService = new CouponService(couponRepo);
        PricingService pricingService = new PricingService(productRepo, couponService);
        CartService cartService = new CartService(cartRepo, productService, inventoryService, authService);
        CheckoutService checkoutService = new CheckoutService(
            cartService, pricingService, productRepo, inventoryRepo, authService);

        // --- Seed data ---
        seedProducts(productRepo, inventoryRepo);
        seedCoupon(couponRepo);

        // --- Demo flow ---
        System.out.println("=== Products ===");
        productService.listProducts().forEach(p ->
            System.out.println(p.getProductName() + " - ₹" + MoneyUtils.format(p.getPrice())));

        String sessionId = authService.signup("Gourab", "g@example.com", "1234567890", "secret");
        System.out.println("\nSigned up. Session: " + sessionId);

        cartService.addItem(sessionId, "p1", 2);
        cartService.addItem(sessionId, "p3", 1);
        cartService.applyCoupon(sessionId, "SAVE10");

        CartTotal total = pricingService.calculate(cartService.getCart(sessionId));
        System.out.println("\n=== Cart Pricing ===");
        System.out.println("Subtotal:  ₹" + MoneyUtils.format(total.getSubtotal()));
        System.out.println("Discount:  ₹" + MoneyUtils.format(total.getDiscount()));
        System.out.println("Total:     ₹" + MoneyUtils.format(total.getTotal()));

        CheckoutResult result = checkoutService.checkout(sessionId);
        System.out.println("\n=== Checkout ===");
        System.out.println("Order ID: " + result.getOrderId());
        System.out.println("Total:    ₹" + MoneyUtils.format(result.getTotal()));
        System.out.println("Cart cleared. Items remaining: "
            + cartService.getCart(sessionId).getItems().size());
    }

    private static void seedProducts(ProductRepo repo, InventoryRepo inventory) {
        repo.save(new Product("p1", "Wireless Mouse",
            MoneyUtils.rupeesToPaise(29.99), "Ergonomic wireless mouse"));
        repo.save(new Product("p2", "Mechanical Keyboard",
            MoneyUtils.rupeesToPaise(89.99), "RGB mechanical keyboard"));
        repo.save(new Product("p3", "USB-C Hub",
            MoneyUtils.rupeesToPaise(45.00), "7-in-1 USB-C hub"));
        inventory.setQty("p1", 50);
        inventory.setQty("p2", 50);
        inventory.setQty("p3", 50);
    }

    private static void seedCoupon(CouponRepo repo) {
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
    }
}
```

---

## Sequence diagrams

### Login and add to cart

```mermaid
sequenceDiagram
    participant Main
    participant AuthService
    participant CartService
    participant InventoryService

    Main->>AuthService: signup(...)
    AuthService-->>Main: sessionId
    Main->>CartService: addItem(sessionId, productId, qty)
    CartService->>AuthService: validateSession(sessionId)
    AuthService-->>CartService: userId
    CartService->>InventoryService: assertStock(productId, qty)
    CartService-->>Main: Cart
```

### Checkout

```mermaid
sequenceDiagram
    participant Main
    participant CheckoutService
    participant PricingService
    participant InventoryRepo
    participant CartService

    Main->>CheckoutService: checkout(sessionId)
    CheckoutService->>CheckoutService: validate items, qty > 0, stock
    CheckoutService->>PricingService: calculate(cart)
    CheckoutService->>InventoryRepo: decrement(each item)
    CheckoutService->>CartService: clearCart(sessionId)
    CheckoutService-->>Main: CheckoutResult
```

---

## Coupon rules

Coupons have **two types**. Each coupon uses exactly one discount rule. Cart amount does **not** choose between flat and percent ? it only gates eligibility via `minSubtotal`.

```
if subtotal < minSubtotal  ?  reject
if type == FLAT            ?  discount = flatAmount
if type == PERCENT         ?  discount = min(subtotal * percent / 100, maxDiscount?)
total = subtotal - discount
```

### Percent coupon — SAVE10

| Field | Value | Meaning |
|-------|-------|---------|
| `type` | `PERCENT` | Percent discount |
| `percent` | `10` | 10% off |
| `maxDiscount` | `1000` | Cap at ₹10.00 |
| `minSubtotal` | `1000` | ₹10.00 minimum |

| Subtotal | Discount | Total |
|----------|----------|-------|
| ₹30.00 | ₹3.00 (10%) | ₹27.00 |
| ₹60.00 | ₹6.00 (10%) | ₹54.00 |
| ₹120.00 | ₹10.00 (capped) | ₹110.00 |

### Flat coupon — FLAT8

| Field | Value | Meaning |
|-------|-------|---------|
| `type` | `FLAT` | Fixed discount |
| `flatAmount` | `800` | ₹8.00 off |
| `minSubtotal` | `1000` | ₹10.00 minimum |

| Subtotal | Discount | Total |
|----------|----------|-------|
| ₹30.00 | ₹8.00 | ₹22.00 |
| ₹60.00 | ₹8.00 | ₹52.00 |

---

## Project structure

```
shopping-cart/
??? README.md
??? src/
    ??? Main.java
    ??? domain/
    ?   ??? Product.java
    ?   ??? User.java
    ?   ??? CartItem.java
    ?   ??? Cart.java
    ?   ??? Coupon.java
    ?   ??? CouponType.java
    ?   ??? Session.java
    ?   ??? CartTotal.java
    ?   ??? CheckoutResult.java
    ??? repository/
    ?   ??? ProductRepo.java
    ?   ??? InMemoryProductRepo.java
    ?   ??? UserRepo.java
    ?   ??? InMemoryUserRepo.java
    ?   ??? InventoryRepo.java
    ?   ??? InMemoryInventoryRepo.java
    ?   ??? CartRepo.java
    ?   ??? InMemoryCartRepo.java
    ?   ??? CouponRepo.java
    ?   ??? InMemoryCouponRepo.java
    ?   ??? AuthRepo.java
    ?   ??? InMemoryAuthRepo.java
    ??? service/
    ?   ??? ProductService.java
    ?   ??? InventoryService.java
    ?   ??? UserService.java
    ?   ??? AuthService.java
    ?   ??? CartService.java
    ?   ??? CouponService.java
    ?   ??? PricingService.java
    ?   ??? CheckoutService.java
    ??? util/
        ??? MoneyUtils.java
```

---

## How to run

Requires **Java 17+** (for `LocalDateTime`, no external dependencies).

```bash
# From project root, compile all sources (PowerShell)
New-Item -ItemType Directory -Force -Path out | Out-Null
javac -d out (Get-ChildItem -Recurse -Filter "*.java" src | ForEach-Object { $_.FullName })

# Run
java -cp out Main
```

```bash
# From project root, compile all sources (bash)
mkdir -p out
find src -name "*.java" > sources.txt
javac -d out @sources.txt

# Run
java -cp out Main
```

Expected console output (demo uses `SAVE10` = 10% off, max ₹10):

```
=== Products ===
Wireless Mouse - ₹29.99
Mechanical Keyboard - ₹89.99
USB-C Hub - ₹45.00

Signed up. Session: <uuid>

=== Cart Pricing ===
Subtotal:  ₹104.98
Discount:  ₹10.00
Total:     ₹94.98

=== Checkout ===
Order ID: <uuid>
Total:    ₹94.98
Cart cleared. Items remaining: 0
```

---

## Out of scope (v1)

- HTTP / REST API
- Persistent database
- Order history storage
- Admin product management
- Multiple coupons per cart
- Tax and shipping
- External libraries (BCrypt, etc.) ? password hashing shown simplified for demo
