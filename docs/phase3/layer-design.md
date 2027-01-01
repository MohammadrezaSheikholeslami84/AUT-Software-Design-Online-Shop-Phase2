# Phase 3 — Stage 1: Layer design

Target structure: **Controller → Service → Repository**. Dependencies point one way only. The domain model (`model`) is shared by all layers and depends on none of them. No feature was added; every phase-two use case (US01–US36) keeps its behaviour.

| Layer | Package | Responsibility | May depend on |
|---|---|---|---|
| Controller | `controller` | Reads console input, checks its **form** (present, whole number, decimal amount, enum name, y/n, list), turns it into values a service accepts, calls one service operation and prints the result or error. | `service`, `model` |
| Service | `service` | Runs the steps of a use case, checks the **store's rules** (ownership, roles, stock, prices, payment state, uniqueness), decides whether to continue or stop, and asks repositories for the data it needs. | `repository` (interfaces only), `model` |
| Repository | `repository` (contracts), `repository.memory` (implementations) | Finds, saves and records domain objects. How data is kept and searched is hidden behind the interface. | `model` |
| Composition root | `bootstrap` | Creates one instance of each repository, injects them into services, and hands services to controllers. | all |

**Form versus rules.** Example, US15 *add to cart*: `CartController` asks for the product ID and the quantity and rejects `"two"` with *Quantity must be a whole number* before any service call. `CartService` then checks the rules: the caller is a signed-in customer, the product exists and can be bought, and the total quantity stays within stock. `ProductRepository.findById` only looks the product up, and `CartRepository.save` records the changed cart.

## Use cases and their split across layers

| Use case | User goal | Input | Controller (form) | Service (rules and steps) | Repository (data read / written) |
|---|---|---|---|---|---|
| US01 Register | Create a customer account | name, email and/or phone, password | `AccountController.register`: reads fields, blank optional fields become absent | `AccountService.registerWithRecoveryCode`: email/phone unique, password hashed, empty cart created, first recovery code issued (no session is opened) | `UserRepository.findByEmail`, `findByPhone`, `save`; `CartRepository.save` |
| US02 Login | Start a session | email or phone, password | `AccountController.login` | `AccountService.login`: non-empty credentials, active user, password matches | `UserRepository.findByContact`; `SessionRepository.save` |
| US03 Logout | End the session | session | `AccountController.logout` | `AccountService.logout`: session must be active | `SessionRepository.findByToken`, `save` |
| US04 Recover password | Reset a forgotten password | contact, recovery code, new password | `AccountController.recoverPassword` | `RecoveryService`: code proves ownership, authorization expires after 15 min and is single-use, all sessions revoked | `UserRepository.findByContact`, `findById`, `save`; `RecoveryChallengeRepository.save`, `findByToken`, `deleteByUserId`; `SessionRepository.findByUserId`, `save` |
| US05–US06 Profile | View / edit own profile | name, email, phone | `AccountController.showProfile`, `updateProfile` (blank keeps old value) | `AccountService.viewProfile`, `updateProfile`: customer only, contacts unique except own | `UserRepository.findByEmail`, `findByPhone`, `save` |
| US07 Addresses | Manage delivery addresses | address fields, address ID | `AccountController.addressMenu` | `AccountService` address operations: own addresses only, one default | `UserRepository.save` |
| US08 Browse | See active products | — | `CatalogController.browse` | `CatalogService.browse`: product and its category active | `ProductRepository.findByKeyword("")`; `CategoryRepository.findById` |
| US09 Details | See one product and its reviews | product ID | `CatalogController.showProductDetails` | `CatalogService.productDetails`, `ReviewService.reviewsForProduct`: only published products; author hidden | `ProductRepository.findById`; `RatingRepository.findByProductId`; `ReviewRepository.countByProductId`, `findByProductId`; `OrderRepository.findByStatus(PAID)` |
| US10 Search | Find products by text | text (≤ 100 chars) | `CatalogController.search` | `CatalogService.search`: length limit, published only | `ProductRepository.findByKeyword` |
| US11 Filter | Narrow by category, price, brand, rating, stock | criteria | `CatalogController.catalogFilters`: amounts and score parsed | `CatalogService.filter`: category must be active; minimum rating applied on computed averages | `ProductRepository.findMatching`; `CategoryRepository.findById` |
| US12 Sort | Order the product list | sort option | `CatalogController.catalogFilters`: enum name parsed | `CatalogService.sort` with injected `ProductSorter` policies | via US08 |
| US13–US14 Categories | List categories and their products | category ID | `CatalogController.printCategories`, `showProductsInCategory` | `CatalogService.activeCategories`, `productsInCategory`: category must be active | `CategoryRepository.findAll`, `findById`; `ProductRepository.findMatching` |
| US15–US19 Cart | Add, view, change, remove, clear | product ID, quantity | `CartController.show`: quantity must be a whole number | `CartService`: owner only, product available, 1 ≤ quantity ≤ stock | `CartRepository.findByOwnerId`, `save`; `ProductRepository.findById` |
| US20–US22 Checkout | Turn the cart into an order with an address | address ID, confirmation | `OrderController.checkout`: y/n answer | `OrderService.beginCheckout` (**delivery address required**, cart not empty, stock, current prices), `selectShippingAddress` (own address), `confirmCheckout` (cart and prices unchanged, reserve stock, clear cart); declining cancels the draft | `OrderRepository.save`, `findById`; `CartRepository.save`; `ProductRepository.findById`, `save`; `InventoryChangeRepository.append` |
| US23–US25 Payment | Pay the server-computed amount; handle results | order ID, gateway reference | `PaymentController`: sandbox choice | `PaymentService`: owned unpaid order, reuse pending attempt, duplicate references rejected, verified amount must match, failure releases stock, idempotent | `PaymentRepository.findByOrderIdAndStatus`, `findByGatewayReference`, `findByOrderId`, `save`; `OrderRepository.save` |
| US26–US27 My orders | List own orders and see one | order ID | `OrderController.myOrders` | `OrderService.myOrders`, `myOrder`: owner only | `OrderRepository.findByCustomerId`, `findById` |
| Cancel unpaid order | Cancel and release stock | order ID | `OrderController.cancel`, `administratorOrders` | `OrderService.cancelMyOrder`, `cancelOrderAsAdministrator`: only DRAFT/PENDING_PAYMENT, no payment in progress | `PaymentRepository.findByOrderIdAndStatus`; `OrderRepository.save`; `ProductRepository.save`; `InventoryChangeRepository.append` |
| US28–US29 Inventory | View and adjust stock with audit | product ID, signed change | `InventoryController.show`: change must be a whole number | `InventoryService`: administrator only, no negative stock, room to release every reservation | `ProductRepository.findAll`, `save`; `OrderRepository.findWithReservedStock`; `InventoryChangeRepository.append`, `findByProductId` |
| US30–US31 Review / rate | Review or rate a purchased product | product ID, text, score | `CatalogController.submitReview`, `submitRating`: score must be a whole number | `ReviewService`: customer with a PAID order containing the product; score 1–5; one rating per customer and product | `OrderRepository.findByCustomerId`; `ReviewRepository.save`; `RatingRepository.save` |
| US32 Reviews list | Read reviews | product ID | `CatalogController.showProductDetails` | `ReviewService.reviewsForProduct` | `ReviewRepository.findByProductId` |
| US33–US35 Admin catalog | Create category/product, edit, deactivate | fields, IDs | `CatalogController.createCategory`, `createProduct`, `editProduct`, `deactivateProduct`: price as decimal, stock as whole number | `CatalogService`: administrator only, unique category name, active category, audited initial stock | `CategoryRepository.findByName`, `save`; `ProductRepository.save`; `InventoryChangeRepository.append` |
| US36 Admin orders | List, filter, inspect orders | status, order ID | `OrderController.administratorOrders`: status parsed as enum | `OrderService.allOrders`, `administrativeOrder`: administrator only | `OrderRepository.findAll`, `findByStatus`, `findById` |

## Responsibilities moved in this phase

| Before (phase 2) | After (phase 3) | Why |
|---|---|---|
| `OrderMenu.checkout` stopped when the customer had no address | `OrderService.beginCheckout` rejects checkout without a delivery address | A rule of the store, not a question of input form |
| `AccountMenu.register` called `register`, `login`, `issueRecoveryCode` and `logout` in sequence | `AccountService.registerWithRecoveryCode` does the whole use case | The controller no longer orchestrates a business flow |
| `AdminMenu` called `CatalogService` and `InventoryService` directly | `AdminMenu` only navigates; `CatalogController` and `InventoryController` handle the actions | One controller per area of responsibility |
| `Integer.parseInt` / `BigDecimal` errors reached the user as raw exception text | `Terminal` reports *… must be a whole number* / *… must be a decimal amount* | Form checks belong to the controller |
| Services scanned `listUsers()`, `listOrders()`, `listPayments()` for the entry they needed | Services call queries such as `findByContact`, `findByCustomerId`, `findByOrderIdAndStatus` | Searching is data access, so it belongs in the repository |
| `ContactDirectory` matching rule shared by two services | `UserRepository.findByContact` | One definition of the contact lookup |
