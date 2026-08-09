# Shopping Cart — System Design & Class Reference (Java)

A simple online store in **plain Java** with an interactive console menu and **in-memory** storage (`HashMap`, `ArrayList`). No framework, no database.

**Features:**

- Product catalogue (list / get details)
- Per-user shopping cart (add, update qty, remove)
- Session auth (signup / login) gating cart and checkout
- Coupon pricing via **Strategy pattern** (`FLAT`, `PERCENT`)
- Checkout with validation, inventory decrement, and cart clear

Money is **INR**, stored as **`BigInteger` paise** (scale 2). Example: `1999` = Rs. 19.99.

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
12. [Known limitations](#known-limitations)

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

| Principle | How it's applied |
|-----------|------------------|
| Cart is data-only | Pricing lives in `PricingService` |
| One cart per user | `Cart.userId` + `CartRepo.findByUserId` |
| Auth gates cart | Cart/Checkout take `sessionId` → `AuthService.validateSession()` |
| Correct money math | `BigInteger` paise via `MoneyUtils` |
| Swappable storage | Repo interface + `InMemory*` impl |
| Extensible discounts | `DiscountStrategy` per `CouponType` |

---

## Design patterns

| Pattern | Where |
|---------|--------|
| **Repository** | `ProductRepo` / `InMemoryProductRepo`, etc. |
| **Constructor DI** | Services wired in `Main` |
| **Static factory** | `Coupon.flat(...)`, `Coupon.percent(...)` |
| **Strategy** | `DiscountStrategy` + `FlatDiscountStrategy` / `PercentDiscountStrategy` |
| **Factory** | `DiscountStrategyFactory` maps `CouponType` → strategy |
| **Facade** | `CheckoutService` orchestrates validate → price → decrement → clear |
| **DTO** | `CartTotal`, `CheckoutResult` |

---

## Class diagram

```mermaid
classDiagram
    direction TB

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
        +flat(...) Coupon
        +percent(...) Coupon
    }

    class DiscountStrategy {
        <<interface>>
        +compute(coupon, subtotal) BigInteger
    }

    class FlatDiscountStrategy
    class PercentDiscountStrategy
    class DiscountStrategyFactory {
        +getStrategy(type) DiscountStrategy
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
        +applyCoupon(...) Cart
        +clearCoupon(...) Cart
        +clearCart(...) Cart
    }

    class CheckoutService {
        +checkout(sessionId) CheckoutResult
    }

    Coupon --> CouponType
    DiscountStrategy <|.. FlatDiscountStrategy
    DiscountStrategy <|.. PercentDiscountStrategy
    DiscountStrategyFactory --> DiscountStrategy
    CouponService --> DiscountStrategyFactory
    CouponService --> CouponRepo
    PricingService --> CouponService
    CartService --> CouponService
    CartService --> AuthService
    CheckoutService --> CartService
    CheckoutService --> PricingService
```

---

## Interactive console

`Main` is choice-based (not a hardcoded demo script).

**Guest menu**

| Choice | Action |
|--------|--------|
| 1 | Sign up |
| 2 | Login |
| 3 | View products |
| 0 | Exit |

**Logged-in menu**

| Choice | Action |
|--------|--------|
| 1 | View products |
| 2 | View cart |
| 3 | Add item |
| 4 | Update quantity |
| 5 | Remove item |
| 6 | Apply coupon |
| 7 | Clear coupon |
| 8 | View pricing |
| 9 | Checkout |
| 10 | Logout |
| 0 | Exit |

**Seed users**

| Email | Password |
|-------|----------|
| `alice@example.com` | `password123` |
| `bob@example.com` | `secret` |

**Seed products**

| ID | Name | Price | Stock |
|----|------|-------|-------|
| `p1` | Wireless Mouse | Rs. 29.99 | 50 |
| `p2` | Mechanical Keyboard | Rs. 89.99 | 2 |
| `p3` | USB-C Hub | Rs. 45.00 | 50 |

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
`userId`, `List<CartItem> items`, `couponCode` (nullable)

### Coupon
Built via factories:

```java
Coupon.flat("FLAT8", flatAmount, minSubtotal, isActive);
Coupon.percent("SAVE10", percent, maxDiscount, minSubtotal, isActive);
```

| Field | Meaning |
|-------|---------|
| `type` | `FLAT` or `PERCENT` |
| `flatAmount` | Used when `FLAT` |
| `percent` / `maxDiscount` | Used when `PERCENT` |
| `minSubtotal` | Rejected at pricing if cart subtotal is below this |
| `isActive` | Rejected at apply / get |

### Session
`sessionId`, `userId`, `expiry` (24 hours)

### CartTotal / CheckoutResult
Immutable result DTOs for pricing and checkout.

---

## Repositories

Each has an interface and `InMemory*` implementation:

| Repo | Backing store |
|------|---------------|
| `ProductRepo` | `Map<productId, Product>` |
| `UserRepo` | `Map<userId, User>` (+ email lookup) |
| `InventoryRepo` | `Map<productId, qty>` |
| `CartRepo` | `Map<userId, Cart>` |
| `CouponRepo` | `Map<code, Coupon>` (uppercase keys) |
| `AuthRepo` | `Map<sessionId, Session>` |

Packages: `repository.product`, `repository.user`, `repository.cart`, etc.

---

## Services

| Service | Responsibility |
|---------|----------------|
| `ProductService` | List / get products |
| `InventoryService` | Stock checks |
| `UserService` | Register (hash password), lookup, verify |
| `AuthService` | Signup/login → session; validate/logout |
| `CouponService` | Load coupon; compute discount via Strategy |
| `PricingService` | Subtotal + coupon → `CartTotal` |
| `CartService` | Cart ops; validates session; validates coupon on apply |
| `CheckoutService` | Validate → price → decrement stock → clear cart |

Cart and checkout APIs take **`sessionId`**, not raw `userId`.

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
│   ├── FlowSmokeTest.java        # Non-interactive flow checks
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
# Compile
javac -d out (Get-ChildItem -Recurse -Filter *.java -Path src | % { $_.FullName })

# Interactive store
java -cp out Main

# Smoke tests (auth, cart, coupons, checkout)
java -cp out FlowSmokeTest
```

On bash/macOS:

```bash
find src -name "*.java" > sources.txt
javac -d out @sources.txt
java -cp out Main
```

---

## Known limitations

| Topic | Notes |
|-------|--------|
| Password hashing | Demo uses `password.hashCode()` — use BCrypt/Argon2 in production |
| Stock reservation | Stock is checked on add and again at checkout; two users can oversell between add and checkout |
| Persistence | All data is in-memory; lost on exit |
| No HTTP API | Console only |
| No order history | Checkout returns a snapshot only |

---

## Out of scope (v1)

- Payment processing
- Database persistence
- Admin product CRUD
- Multiple coupons per cart
- Tax / shipping
