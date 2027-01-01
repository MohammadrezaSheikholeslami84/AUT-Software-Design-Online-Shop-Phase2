# Phase 3 — Stage 3: Connecting the layers with dependency injection

## Constructor injection

Every service receives the repositories it uses through its constructor. Each parameter type is the repository **interface**, and each field is `private final`:

```java
public CartService(CartRepository carts, AccessControl access, CatalogService catalog)
public OrderService(OrderRepository orders, PaymentRepository payments, Clock clock,
                    AccessControl access, CartService carts, InventoryService inventory,
                    CatalogService catalog)
```

No service creates a repository or knows an implementation class. `LayerDependencyTests.constructorInjection` checks this with reflection for all nine services.

## Composition root

`bootstrap/StoreApplication` is the only class that names concrete implementations:

1. It creates **one** instance of each in-memory repository.
2. It passes the **same** instance to every service that reads or writes that data. For example `OrderRepository` is shared by `CatalogService` (units sold), `InventoryService` (reservations), `OrderService` and `ReviewService` (purchase check), and `ProductRepository` by `CatalogService` and `InventoryService`. A stock change made by `InventoryService` is therefore seen by `CatalogService` at once (`ServiceLayerTests.sharedRepositoryInstance`).
3. It builds the services, seeds the sandbox administrator, and, through `newConsole()`, hands the services to the controllers (`ConsoleApp` and its controllers).

`Main` only calls the composition root, adds demo products and starts the console.

```text
Main ─► StoreApplication ─► ConsoleApp ─► *Controller ─► *Service ─► *Repository (interface)
                          └─ creates ─► InMemory*Repository (one shared instance each) ┘
```

## Review of all phase-two use cases

| Check | Result |
|---|---|
| Controller accesses a repository directly | None. `controller` imports only `service` and `model` (`LayerDependencyTests`). |
| Service depends on a repository implementation | None. Only `bootstrap` imports `repository.memory`. |
| Duplicated rules | Product existence and purchasability are defined once (`CatalogService.requireProduct`, `requireAvailableProduct`) and reused by cart, order, inventory and review services; authorization once in `AccessControl`; the contact lookup once in `UserRepository.findByContact`; the "payment in progress" query once in `PaymentRepository.findByOrderIdAndStatus`. |
| Business flow in a controller | Removed: the checkout address rule moved to `OrderService.beginCheckout`, and registration with its first recovery code moved to `AccountService.registerWithRecoveryCode`. |
| Changed state not written back | Every service calls the matching `save`/`append` after changing an entity, so a non-memory implementation would persist the same changes. `ServiceLayerTests` checks that `CartService` writes through `CartRepository` after every command. |
| Behaviour preserved | The 22 phase-one/phase-two acceptance scenarios (258 assertions) pass with their test logic unchanged. Only the way the tests obtain the application and the console changed (`bootstrap.StoreApplication`, `app.newConsole()`). |

## Observable differences (no new features)

- Malformed numbers and amounts are now reported as *X must be a whole number* or *X must be a decimal amount* instead of Java's raw parser text. The operation is still refused and nothing changes.
- Checking out without an address is still refused before an order is created. The message is now printed as `Error: Add a delivery address before checkout`, because the rule comes from the service.
- Registration in the console no longer opens and immediately closes a hidden login session to issue the recovery code. The code and the messages shown to the user are the same.
- If a repository ever reports `DataAccessException`, the console prints *Error: the operation could not be completed: …* and keeps running.
