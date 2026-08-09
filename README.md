# Shopping Cart — System Design & Class Reference (Java)

A simple online store in **plain Java** with an interactive console menu and **in-memory** storage (`ConcurrentHashMap` and related concurrent structures). No framework, no database.

**Features:**

- Product catalogue (list / get details)
- Per-user shopping cart (add, update qty, remove)
- Session auth (signup / login) gating cart and checkout
- Coupon pricing via **Strategy pattern** (`FLAT`, `PERCENT`)
- Checkout with validation, inventory decrement, and cart clear

Money is **INR**, stored as `BigInteger` **paise** (scale 2). Example: `1999` = Rs. 19.99.

---



## Table of contents

1. [Architecture](#architecture)
2. [Design patterns](#design-patterns)
3. [Class diagram](#class-diagram)
4. [Interactive console](#interactive-console)
5. [Models](#models)
6. [Repositories](#repositories)
7. [Services](#services)
8. [Discount Strategy](#discount-strategy)
9. [Coupon rules](#coupon-rules)
10. [Project structure](#project-structure)
11. [How to run](#how-to-run)
12. [Concurrency handling](#concurrency-handling)
13. [Known limitations](#known-limitations)

---



## Architecture

```
Main (interactive menu)
        │
        ▼
Service layer
  Auth · Product · Cart · Coupon · Pricing · Inventory · Checkout
        │
        ▼
Repository interfaces + InMemory* implementations
        │
        ▼
Models (Product, User, Cart, Coupon, Session, ...)
```


| Principle            | How it's applied                                                 |
| -------------------- | ---------------------------------------------------------------- |
| Cart is data-only    | Pricing lives in `PricingService`                                |
| One cart per user    | `Cart.userId` + `CartRepo.findByUserId`                          |
| Auth gates cart      | Cart/Checkout take `sessionId` → `AuthService.validateSession()` |
| Correct money math   | `BigInteger` paise via `MoneyUtils`                              |
| Swappable storage    | Repo interface + `InMemory*` impl                                |
| Extensible discounts | `DiscountStrategy` per `CouponType`                              |


---



## Design patterns


| Pattern            | Where                                                                   |
| ------------------ | ----------------------------------------------------------------------- |
| **Repository**     | `ProductRepo` / `InMemoryProductRepo`, etc.                             |
| **Constructor DI** | Services wired in `Main`                                                |
| **Static factory** | `Coupon.flat(...)`, `Coupon.percent(...)`                               |
| **Strategy**       | `DiscountStrategy` + `FlatDiscountStrategy` / `PercentDiscountStrategy` |
| **Factory**        | `DiscountStrategyFactory` maps `CouponType` → strategy                  |
| **Facade**         | `CheckoutService` orchestrates validate → price → decrement → clear     |
| **DTO**            | `CartTotal`, `CheckoutResult`                                           |


---



## Class diagram

```mermaid
classDiagram
    direction TB

    %% ===== Enums =====
    class CouponType {
        <<enumeration>>
        FLAT
        PERCENT
    }

    %% ===== Models =====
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

    class Session {
        +String sessionId
        +String userId
        +LocalDateTime expiry
    }

    class CartItem {
        +String productId
        +int qty
        +setQty(qty)
    }

    class Cart {
        +String userId
        +ConcurrentHashMap~String,CartItem~ items
        +String couponCode
        +getItems() Collection
        +setCouponCode(code)
    }

    class Coupon {
        +String couponCode
        +CouponType type
        +BigInteger minSubtotal
        +boolean isActive
        +BigInteger flatAmount
        +int percent
        +BigInteger maxDiscount
        +flat(...) Coupon$
        +percent(...) Coupon$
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

    Cart "1" *-- "*" CartItem : items
    Cart --> Coupon : couponCode
    Coupon --> CouponType
    Session --> User : userId
    CheckoutResult --> CartItem : items
    CheckoutResult --> User : userId

    %% ===== Repositories =====
    class ProductRepo {
        <<interface>>
        +findAll() List~Product~
        +findById(id) Optional~Product~
        +save(product) Product
    }
    class InMemoryProductRepo

    class UserRepo {
        <<interface>>
        +findById(id) Optional~User~
        +findByEmail(email) Optional~User~
        +save(user) User
    }
    class InMemoryUserRepo

    class InventoryRepo {
        <<interface>>
        +getQty(productId) int
        +increment(productId, qty)
        +decrement(productId, qty)
    }
    class InMemoryInventoryRepo

    class CartRepo {
        <<interface>>
        +findByUserId(userId) Optional~Cart~
        +save(cart) Cart
        +getOrCreate(userId) Cart
    }
    class InMemoryCartRepo

    class CouponRepo {
        <<interface>>
        +findByCode(code) Optional~Coupon~
        +save(coupon) Coupon
    }
    class InMemoryCouponRepo

    class AuthRepo {
        <<interface>>
        +save(session) Session
        +findBySessionId(id) Optional~Session~
        +delete(sessionId)
    }
    class InMemoryAuthRepo

    ProductRepo <|.. InMemoryProductRepo
    UserRepo <|.. InMemoryUserRepo
    InventoryRepo <|.. InMemoryInventoryRepo
    CartRepo <|.. InMemoryCartRepo
    CouponRepo <|.. InMemoryCouponRepo
    AuthRepo <|.. InMemoryAuthRepo

    ProductRepo ..> Product
    UserRepo ..> User
    CartRepo ..> Cart
    CouponRepo ..> Coupon
    AuthRepo ..> Session

    %% ===== Coupon strategies =====
    class DiscountStrategy {
        <<interface>>
        +compute(coupon, subtotal) BigInteger
    }
    class FlatDiscountStrategy
    class PercentDiscountStrategy
    class DiscountStrategyFactory {
        +getStrategy(type) DiscountStrategy
    }

    DiscountStrategy <|.. FlatDiscountStrategy
    DiscountStrategy <|.. PercentDiscountStrategy
    DiscountStrategyFactory --> DiscountStrategy
    DiscountStrategyFactory --> CouponType
    DiscountStrategy ..> Coupon

    %% ===== Services =====
    class UserService {
        +register(...) User
        +getUser(userId) User
        +getUserByEmail(email) User
        +verifyPassword(user, password) boolean
    }

    class AuthService {
        +signup(...) String
        +login(email, password) String
        +validateSession(sessionId) String
        +logout(sessionId)
    }

    class ProductService {
        +listProducts() List~Product~
        +getProduct(productId) Product
    }

    class InventoryService {
        +getStock(productId) int
        +hasStock(productId, qty) boolean
        +assertStock(productId, qty)
        +incrementStock(productId, qty)
        +decrement(productId, qty)
    }

    class CouponService {
        +getCoupon(code) Coupon
        +computeDiscount(coupon, subtotal) BigInteger
    }

    class PricingService {
        +calculate(cart) CartTotal
    }

    class CartService {
        +getCart(sessionId) Cart
        +addItem(...) Cart
        +updateQty(...) Cart
        +removeItem(...) Cart
        +applyCoupon(...) Cart
        +clearCoupon(...) Cart
        +clearCart(...) Cart
        +clearCartUnlocked(cart)
    }

    class CheckoutService {
        +checkout(sessionId) CheckoutResult
    }

    class MoneyUtils {
        <<utility>>
        +rupeesToPaise(amount) BigInteger$
        +percentOf(amount, percent) BigInteger$
        +subtract(a, b) BigInteger$
        +format(paise) String$
    }

    UserService --> UserRepo
    AuthService --> AuthRepo
    AuthService --> UserService
    ProductService --> ProductRepo
    InventoryService --> InventoryRepo
    CouponService --> CouponRepo
    CouponService --> DiscountStrategyFactory
    PricingService --> ProductRepo
    PricingService --> CouponService
    PricingService ..> CartTotal
    PricingService ..> MoneyUtils
    CartService --> CartRepo
    CartService --> ProductService
    CartService --> InventoryService
    CartService --> AuthService
    CartService --> CouponService
    CheckoutService --> CartService
    CheckoutService --> PricingService
    CheckoutService --> ProductRepo
    CheckoutService --> InventoryService
    CheckoutService --> AuthService
    CheckoutService ..> CheckoutResult
    PercentDiscountStrategy ..> MoneyUtils
```



---



## Interactive console

`Main` is choice-based (not a hardcoded demo script).

**Guest menu**


| Choice | Action        |
| ------ | ------------- |
| 1      | Sign up       |
| 2      | Login         |
| 3      | View products |
| 0      | Exit          |


**Logged-in menu**


| Choice | Action          |
| ------ | --------------- |
| 1      | View products   |
| 2      | View cart       |
| 3      | Add item        |
| 4      | Update quantity |
| 5      | Remove item     |
| 6      | Apply coupon    |
| 7      | Clear coupon    |
| 8      | View pricing    |
| 9      | Checkout        |
| 10     | Logout          |
| 0      | Exit            |


**Seed users**


| Email               | Password      |
| ------------------- | ------------- |
| `alice@example.com` | `password123` |
| `bob@example.com`   | `secret`      |


**Seed products**


| ID   | Name                | Price     | Stock |
| ---- | ------------------- | --------- | ----- |
| `p1` | Wireless Mouse      | Rs. 29.99 | 50    |
| `p2` | Mechanical Keyboard | Rs. 89.99 | 2     |
| `p3` | USB-C Hub           | Rs. 45.00 | 50    |


**Seed coupons:** `SAVE10`, `FLAT8` (active), `EXPIRED10` (inactive)

---



## Models



### Product

`productId`, `productName`, `price` (`BigInteger` paise), `description`

### User

`userId`, `name`, `email`, `phone`, `passwordHash` (never store raw password)

### CartItem

`productId`, `qty` (must be `> 0` while in cart)

### Cart

`userId`, `ConcurrentHashMap<productId, CartItem> items`, `couponCode` (nullable, `volatile`)

### Coupon

Built via factories:

```java
Coupon.flat("FLAT8", flatAmount, minSubtotal, isActive);
Coupon.percent("SAVE10", percent, maxDiscount, minSubtotal, isActive);
```


| Field                     | Meaning                                            |
| ------------------------- | -------------------------------------------------- |
| `type`                    | `FLAT` or `PERCENT`                                |
| `flatAmount`              | Used when `FLAT`                                   |
| `percent` / `maxDiscount` | Used when `PERCENT`                                |
| `minSubtotal`             | Rejected at pricing if cart subtotal is below this |
| `isActive`                | Rejected at apply / get                            |




### Session

`sessionId`, `userId`, `expiry` (24 hours)

### CartTotal / CheckoutResult

Immutable result DTOs for pricing and checkout.

---



## Repositories

Each has an interface and `InMemory*` implementation:


| Repo            | Backing store                                                                                                |
| --------------- | ------------------------------------------------------------------------------------------------------------ |
| `ProductRepo`   | `ConcurrentHashMap<productId, Product>`                                                                      |
| `UserRepo`      | `ConcurrentHashMap<userId, User>` (+ email lookup)                                                           |
| `InventoryRepo` | `ConcurrentHashMap<productId, AtomicInteger>` — API: `getQty` / `increment` / `decrement` only (no `setQty`) |
| `CartRepo`      | `ConcurrentHashMap<userId, Cart>` (`getOrCreate` via `computeIfAbsent`)                                      |
| `CouponRepo`    | `ConcurrentHashMap<code, Coupon>` (uppercase keys)                                                           |
| `AuthRepo`      | `ConcurrentHashMap<sessionId, Session>`                                                                      |


Packages: `repository.product`, `repository.user`, `repository.cart`, etc.

---



## Services


| Service            | Responsibility                                                     |
| ------------------ | ------------------------------------------------------------------ |
| `ProductService`   | List / get products                                                |
| `InventoryService` | Lock-free reads; per-product locked `incrementStock` / `decrement` |
| `UserService`      | Register (hash password), lookup, verify                           |
| `AuthService`      | Signup/login → session; validate/logout                            |
| `CouponService`    | Load coupon; compute discount via Strategy                         |
| `PricingService`   | Subtotal + coupon → `CartTotal`                                    |
| `CartService`      | Cart ops; validates session; validates coupon on apply             |
| `CheckoutService`  | Validate → price → decrement stock → clear cart                    |


Cart and checkout APIs take `sessionId`, not raw `userId`.

---



## Discount Strategy

```
CouponService.computeDiscount
        │
        ├─ check minSubtotal
        │
        ▼
DiscountStrategyFactory.getStrategy(coupon.type)
        │
        ├─ FLAT    → FlatDiscountStrategy
        └─ PERCENT → PercentDiscountStrategy
```

**Files:** `src/service/coupon/strategy/`

- `DiscountStrategy` — interface
- `FlatDiscountStrategy` — returns flat amount (capped at subtotal)
- `PercentDiscountStrategy` — percent of subtotal, optional max cap
- `DiscountStrategyFactory` — `EnumMap` of type → strategy

To add a new coupon type: implement `DiscountStrategy`, register in the factory, add enum value.

`CouponService` keeps shared rules (exists, active, min subtotal). Strategies only do discount math.

---



## Coupon rules



### SAVE10 (`PERCENT`)

- 10% off, max discount Rs. 10.00
- Min subtotal Rs. 10.00

Example: subtotal Rs. 104.98 → raw 10% = 10.498 → capped to **Rs. 10.00** → total **Rs. 94.98**

### FLAT8 (`FLAT`)

- Flat Rs. 8.00 off
- Min subtotal Rs. 10.00



### EXPIRED10

- Same shape as SAVE10 but `isActive = false` (rejected on apply)

---



## Project structure

```
shopping-cart/
├── README.md
├── src/
│   ├── Main.java                 # Interactive console
│   ├── CriticalFlowTest.java     # Critical flows + concurrency checks
│   ├── enums/CouponType.java
│   ├── models/                   # Product, User, Cart, Coupon, ...
│   ├── util/MoneyUtils.java
│   ├── repository/
│   │   ├── product/  user/  inventory/  cart/  coupon/  auth/
│   └── service/
│       ├── product/  inventory/  user/  auth/
│       ├── cart/  pricing/  checkout/
│       └── coupon/
│           ├── CouponService.java
│           └── strategy/         # Strategy pattern
└── out/                          # javac output
```

---



## How to run

Requires **Java 11+** (uses `var`, `LocalDateTime`).

```bash
# Compile (from project root)
javac -d out (Get-ChildItem -Recurse -Filter *.java -Path src | % { $_.FullName })

# Interactive store
java -cp out Main

# Critical flows + concurrency tests
java -cp out CriticalFlowTest
```

On bash/macOS:

```bash
find src -name "*.java" > sources.txt
javac -d out @sources.txt
java -cp out Main
java -cp out CriticalFlowTest
```

`src/CriticalFlowTest.java` covers signup/login, cart isolation & edge cases (qty 0 / last item), auth gating across users, coupon/discount math, checkout, and concurrency (no oversell, exact parallel inc/dec, same-user cart adds).
---



## Concurrency handling

This section is the full record of concurrency work. The console `Main` is still single-threaded; services and repos are written so multiple callers can share one in-memory process safely.

### Goals

- Safe shared maps (no `HashMap` corruption under parallel access)
- No oversell at **checkout** across users
- Stable **same-user** cart while checkout runs
- Keep reads cheap (no read locks on inventory)



### 1. Concurrent data structures


| Location                 | Before                | After                                                 |
| ------------------------ | --------------------- | ----------------------------------------------------- |
| All `InMemory*Repo` maps | `HashMap`             | `ConcurrentHashMap`                                   |
| Inventory quantity       | `Integer` in map      | `AtomicInteger`; `decrement` uses a CAS retry loop    |
| Inventory API            | had absolute `setQty` | **Removed** — only `getQty`, `increment`, `decrement` |
| `Cart` line items        | `ArrayList<CartItem>` | `ConcurrentHashMap<productId, CartItem>`              |
| `Cart.couponCode`        | plain field           | `volatile`                                            |
| Cart create              | find + save race      | `CartRepo.getOrCreate` → `computeIfAbsent`            |


Seeding stock uses `InventoryService.incrementStock` (not a direct repo `setQty`).

### 2. Optimistic vs pessimistic (how we use both)


| Style                      | Where                                           | Mechanism                                                                                   |
| -------------------------- | ----------------------------------------------- | ------------------------------------------------------------------------------------------- |
| **Optimistic / lock-free** | `InMemoryInventoryRepo.increment` / `decrement` | `AtomicInteger.addAndGet` / `compareAndSet` loop — no monitor for the single counter update |
| **Pessimistic**            | `InventoryService` writes                       | `synchronized` on a per-`productId` lock object                                             |
| **Pessimistic**            | `CartService` mutations                         | `synchronized (cart)`                                                                       |
| **Pessimistic**            | `CheckoutService.checkout`                      | `synchronized (this)` then `synchronized (cart)`                                            |


`ConcurrentHashMap` alone is not pessimistic locking; it only makes the map structure thread-safe. CAS on `AtomicInteger` is the optimistic path for one SKU’s qty.

### 3. Locking tradeoffs (chosen)


| #   | Area               | Choice                              | Implementation                                                                                   |
| --- | ------------------ | ----------------------------------- | ------------------------------------------------------------------------------------------------ |
| 1B  | Inventory          | Per-product lock on **writes only** | `ConcurrentHashMap<productId, Object> productLocks`; lock wraps `incrementStock` and `decrement` |
| —   | Inventory reads    | No locks                            | `getStock` / `hasStock` / `assertStock` are lock-free (`AtomicInteger.get`)                      |
| 2A  | Checkout           | Whole-method sync                   | `synchronized (this)` on `CheckoutService` — one checkout at a time globally                     |
| 3A  | Cart               | Sync on cart instance               | All cart mutations + checkout critical section use `synchronized (cart)`                         |
| 4C  | User registration  | Best-effort                         | Concurrent duplicate-email signup accepted for demo                                              |
| 5A  | Auth sessions      | CHM only                            | No service locks; delete on **logout** or when **validate** sees expiry                          |
| 6   | Products / coupons | CHM only                            | Immutable models; read-mostly after seed                                                         |




### 4. Inventory service API

```
getStock / hasStock / assertStock  → lock-free reads (assert is advisory)
incrementStock(productId, qty)    → synchronized (lockFor(productId)) → repo.increment
decrement(productId, qty)         → synchronized (lockFor(productId)) → repo.decrement (CAS)
```

Why not `synchronized (product)`? Stock lives in the inventory map, not on the immutable `Product` DTO. Locking by `productId` keeps the stock domain separate from catalog objects.

Why remove `setQty`? Absolute set could bypass the increment/decrement story and race with CAS. Restock/seed only via `increment`.

### 5. How the locks fit together

```
Cart ops (same user)     → synchronized (cart)
                           [may call assertStock — lock-free]
Checkout                 → synchronized (CheckoutService)
                           then synchronized (cart)
                           then decrement per line (per-product write lock)
Stock increment/decrement→ synchronized (lock for that productId)
Auth validate / logout   → ConcurrentHashMap get/remove
Catalog / coupons        → ConcurrentHashMap + immutable models
```

**Checkout lock order** (must stay consistent to avoid deadlock):

1. `CheckoutService` monitor
2. User’s `Cart` monitor
3. Per-product inventory locks (inside `decrement`)

Cart ops take cart → product lock (if they ever write stock; today they only assert). Same relative order as checkout.

### 6. What each checkout lock is for


| Lock                  | Protects                                                                                                                                                |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `synchronized (this)` | **Cross-user** (and same-user) concurrent checkouts — shared stock can’t be claimed twice in interleaved checkouts                                      |
| `synchronized (cart)` | **Same-user cart edits** (`addItem` / `updateQty` / …) while checkout is pricing/decrementing/clearing — cart methods do **not** take the checkout lock |


Same-user double `checkout` alone would already be serialized by `synchronized (this)`. The inner cart lock is for checkout ‖ cart mutation, not for double checkout.

Checkout steps under those locks:

1. Validate session; load cart
2. Snapshot lines; advisory `assertStock` per line
3. Price cart
4. `decrement` each line (hard stock enforce)
5. `clearCartUnlocked(cart)` while still holding the cart lock



### 7. Auth delete behavior

Every `validateSession` **checks** expiry. It **deletes** only if that thread sees the session as already expired. A successful validate on a live session does not delete. `logout` always removes the session id.

---



## Known limitations


| Topic             | Notes                                                                                                          |
| ----------------- | -------------------------------------------------------------------------------------------------------------- |
| Password hashing  | Demo uses `password.hashCode()` — use BCrypt/Argon2 in production                                              |
| Stock reservation | Add-to-cart check is advisory; hard enforce is at checkout (see [Concurrency handling](#concurrency-handling)) |
| Duplicate email   | Concurrent register of the same email is not strictly unique                                                   |
| Persistence       | All data is in-memory; lost on exit                                                                            |
| No HTTP API       | Console only                                                                                                   |
| No order history  | Checkout returns a snapshot only                                                                               |


---

