# Write-up

## 1. What I asked the AI to do, and what I wrote or decided myself

I asked the AI to implement a plain-Java shopping cart: product catalogue, per-user cart, pricing, coupons, checkout, and later an interactive console menu, concurrency handling, and critical-flow tests.

I owned the design choices. I sketched the main classes (Product, User, CartItem, Cart, Coupon) and then decided the important rules: cart belongs to a `userId`, pricing stays in a separate `PricingService` (not on Cart), money as `BigInteger` paise, hashed password storage, coupon repo + service, and a `CheckoutService` that validates stock/qty and clears the cart after success. I also chose the package layout (`models`, `enums`, repo/service subfolders),session-gated cart/checkout. For concurrency, the AI listed options; I picked the trade-offs myself.

## 2. Where I overrode, corrected, or threw away AI output — and why

- **Coupons:** The first model mixed flat and percent on one coupon (driven by amount). I rejected that — a coupon is either FLAT or PERCENT, not both.
- **Session on cart:** Cart updates and checkout were not properly tied to `sessionId`; I made auth required so one user cannot touch another’s cart.
- **Concurrency cleanup:** I removed read locks on inventory (unnecessary for our model), dropped `setQty` in favor of increment/decrement only, and pushed back when nested `synchronized` looked redundant.



## 3. Biggest trade-offs (and alternatives)

1. `BigInteger` **paise vs** `double` **/** `BigDecimal`**:** Floats break money math. Paise as integers keeps INR to 2 decimals exact. `BigDecimal` was an alternative; `BigInteger` + scale-2 helpers was enough and simpler for this codebase.
2. `ConcurrentHashMap` **vs synchronized** `HashMap`**:** A plain `HashMap` wrapped in `Collections.synchronizedMap` (or locking the whole map) is simpler but serializes most access. `ConcurrentHashMap` allows finer-grained concurrent reads/updates, which fits cart/inventory under concurrent requests better.
3. **Optimistic CAS vs pessimistic** `synchronized` **locks:** Inventory stock uses optimistic CAS (`AtomicInteger.compareAndSet`) so concurrent decrements retry without holding a lock for the whole update — good for high contention on a single counter. Cart mutations and checkout use pessimistic locks (`synchronized` on the cart, plus per-product locks on inventory writes) because those steps change several fields together and need a clear critical section. Blanket method-level `synchronized` would have been simpler but coarser; CAS alone would not protect multi-step cart/checkout consistency.



## 4. What’s missing / what I’d do with another day

- **Coupon usages:** track `remainingUses` on each coupon and decrement one use on successful checkout (reject when exhausted).
- **Order history:** save each `CheckoutResult` in memory and let a logged-in user view their past orders.
- Replace `hashCode()` password hashing with something real (e.g. bcrypt) and tighten session expiry cleanup.
- Add persistence (or at least a clear repository swap to a DB) and proper Maven/Gradle so tests live outside `src` cleanly.
- Optional thin REST/API or UI — the domain is ready; only the console sits on top today.
