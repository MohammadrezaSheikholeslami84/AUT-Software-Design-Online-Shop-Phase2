# Phase 3 — Stage 2: Repository contracts and implementation

Each service asks for data through an interface in `ir.ac.aut.onlineshop.repository`. The interfaces list only the operations that a current use case needs, so not every repository has full CRUD (for example reviews are never edited or deleted, and the inventory audit can only be appended to). The Javadoc of each method names the use cases that call it. The shared rules are in `repository/package-info.java`.

## Shared contract rules

| Aspect | Rule (same meaning for every caller) |
|---|---|
| Input | Plain identifiers or search values from the domain. A `null` or unknown ID is not an error: the lookup finishes with an empty result. Entities passed to `save`/`append` must be non-null (`NullPointerException`). |
| Successful read | A single lookup returns `Optional.of(entity)`; a list lookup returns an **immutable snapshot** in insertion order. Returned entities are the managed instances, and their domain methods change their state. |
| Empty result | `Optional.empty()` or an empty list means *the lookup completed and nothing matched*. It never signals a failure. |
| Successful write | After `save` returns, every later lookup by the entity's key sees the saved state. Saving again with the same key replaces the entry. |
| Data access failure | If a read or write cannot be completed, the method throws `DataAccessException` (unchecked, `repository` package). Nothing is returned, so a failure can never be mistaken for "not found". |

**Why two signals.** In `findById` an empty `Optional` means the search finished and no entity has that ID. If the read itself failed and the method still returned an empty result, `OrderService` would wrongly tell the customer *Order not found*, and `AccountService.login` would wrongly say *Invalid login credentials*. With `DataAccessException` the service does not reach its "not found" branch, and the exception is propagated unchanged. `ServiceLayerTests.dataAccessFailurePropagates` checks exactly this. Each service then applies its own use-case rule to an empty result: `OrderService` turns an empty order lookup into *Order not found*, while `PaymentService.requestPayment` treats an empty pending-attempt list as "create a new attempt".

## Operations extracted from the use cases

| Repository | Method | Use cases | Success | Empty |
|---|---|---|---|---|
| `UserRepository` | `findById(userId)` | all authenticated use cases, US04 | the user | no user with the ID |
| | `findByEmail(email)` | US01, US06 uniqueness | user with that email (case and spaces ignored) | email unused |
| | `findByPhone(phone)` | US01, US06 uniqueness | user with that phone (spaces ignored) | phone unused |
| | `findByContact(emailOrPhone)` | US02, US04 | first user whose email or phone matches | no such account |
| | `save(user)` | US01, US04, US06, US07 | later lookups see the new state | — |
| `SessionRepository` | `findByToken(token)` | all authenticated use cases | session, active or not | token never issued |
| | `findByUserId(userId)` | US04 revoke sessions | the user's sessions | none |
| | `save(session)` | US02, US03, US04 | state visible by token | — |
| `RecoveryChallengeRepository` | `findByToken(token)` | US04 complete | challenge, expired or not | unknown or removed |
| | `save(challenge)` | US04 start | findable by token | — |
| | `deleteByUserId(userId)` | US04 new code / complete | no challenge of the user remains | nothing to delete is fine |
| `CategoryRepository` | `findById(id)` | US08–US14, US33–US34 | category, active or not | unknown |
| | `findByName(name)` | category creation | category with that name (case and spaces ignored) | name free |
| | `findAll()` | US13 | all categories in creation order | no categories |
| | `save(category)` | creation, deactivation | visible to all lookups | — |
| `ProductRepository` | `findById(id)` | US09, US15–US17, US20, US29–US31, US34–US35 | product, active or not | unknown |
| | `findAll()` | US12, US28, admin list | all products | none |
| | `findByKeyword(keyword)` | US08, US10 | name/description/brand contain it (case-insensitive; empty matches all) | no match |
| | `findMatching(filter)` | US11, US14 | products matching category, price range, brand, in-stock | no match |
| | `save(product)` | US20, US24, US29, US33–US35 | visible to all lookups | — |
| `CartRepository` | `findByOwnerId(ownerId)` | US15–US20 | the customer's cart | customer has no cart |
| | `save(cart)` | US01, US15–US20 | visible by owner | — |
| `OrderRepository` | `findById(id)` | US20–US27, US36 | the order | unknown |
| | `findByCustomerId(customerId)` | US26, US30–US31 | that customer's orders | none |
| | `findAll()` | US36 without filter | all orders | none |
| | `findByStatus(status)` | US36 filter, US12 units sold | orders in the status | none |
| | `findWithReservedStock()` | US29 release capacity | orders holding stock | none |
| | `save(order)` | US20–US25, cancellation | visible to all lookups | — |
| `PaymentRepository` | `findByGatewayReference(ref)` | US23 duplicate check, US24–US25 | the attempt | unknown reference |
| | `findByOrderId(orderId)` | payment history | the order's attempts | none |
| | `findByOrderIdAndStatus(orderId, status)` | US23 reuse pending, cancellation guard | attempts in that status | none |
| | `save(attempt)` | US23–US25 | visible by reference and order | — |
| `ReviewRepository` | `findByProductId(productId)` | US32 | the product's reviews | none |
| | `countByProductId(productId)` | US09 | number of reviews | 0 |
| | `save(review)` | US30 | included in findByProductId | — |
| `RatingRepository` | `findByProductId(productId)` | US09, US11, US12 | ratings of the product | none |
| | `save(rating)` | US31 (replaces same customer + product) | included in findByProductId | — |
| `InventoryChangeRepository` | `findByProductId(productId)` | US29 history | changes in recording order | none |
| | `append(change)` | product creation, US20, US24, US29, cancellation | last entry of findByProductId | — |

Every method throws `DataAccessException` when its read or write cannot be completed.

## Where searching happens

Searching for an entity by a key or an attribute is done **inside** the repository. A service never fetches a whole list to loop over it looking for an ID:

- `AccessControl` uses `SessionRepository.findByToken` and `UserRepository.findById`.
- `AccountService.login` and `RecoveryService.startRecovery` use `findByContact` (replacing the phase-two `ContactDirectory` helper and the scan of `listUsers()`).
- `OrderService.cancel` and `PaymentService.requestPayment` use `findByOrderIdAndStatus(orderId, PENDING)` instead of scanning every payment.
- `InventoryService.stockHistory` uses `InventoryChangeRepository.findByProductId`.

Two checks stay in the service on purpose, because they are rules and not storage attributes:

- *Published* (product active **and** its category active) spans two aggregates and decides what customers may see, so `CatalogService` applies it to repository results.
- *Minimum rating* is computed from ratings, not stored on the product, so `findMatching` ignores it and `CatalogService.filter` applies it to the computed average.

## In-memory implementation

`repository.memory` holds one class per interface (`InMemoryUserRepository`, `InMemoryProductRepository`, …). Each keeps insertion-ordered maps, so listing order matches the phase-two behaviour. Each returns `List.copyOf` / stream `toList()` snapshots and contains no use-case rules. These classes replace the phase-two `InMemoryStore` and its nine per-service `…Data` interfaces. `RecoveryChallenge` moves from `service` to `model`, because a repository contract refers to it.

The contracts are checked by `RepositoryContractTests` (empty results, write visibility, snapshot immutability, query semantics, replacement of ratings, and failure raised as an exception rather than an empty result).
