# Phase-one requirements retained in phase two

Trace to the official first-part brief (US01–US36, pp. 2–19). These are implementation and regression-test references, not a claim of exhaustive test coverage of every possible input. The original scenarios and assertions remain. Payment fixtures now inject their gateway explicitly. The listed scenario groups passed.

| Story | Requirement and key constraints | Implementing entry points | Acceptance scenario group |
|---|---|---|---|
| US01 | Registration; contact required and unique, valid format, hashed password | AccountService.register, User, PasswordHasher | identityAndAddresses |
| US02 | Valid login; reject empty/incorrect credentials | AccountService.login, AccessControl | identityAndAddresses |
| US03 | Logout invalidates session | AccountService.logout, AccessControl | identityAndAddresses, cartsAndOwnership |
| US04 | Recover via registered contact and proof | AccountService → RecoveryService | identityAndAddresses, recoveryExpiration, recoveryCodeLifecycle, consoleRegistrationAndRecovery |
| US05 | View profile without password | AccountService.viewProfile, Profile | identityAndAddresses |
| US06 | Update valid profile; reject duplicate contacts | AccountService.updateProfile, User | identityAndAddresses |
| US07 | Add/edit/remove own valid addresses | AccountService address methods, User, AddressDetails | identityAndAddresses |
| US08 | Browse active products, nonnegative price and stock | CatalogService.browse, Product, Money | catalogAndFiltering |
| US09 | Product details, category, images, stock, rating/reviews | CatalogService.productDetails, ReviewService.reviewsForProduct | catalogAndFiltering, inventoryReviewsAndAdmin |
| US10 | Search active products, length ≤100, empty result handling | CatalogService.search, CatalogMenu.printProducts | catalogAndFiltering |
| US11 | Filter by valid category, price, brand, rating and stock | CatalogService.filter, ProductFilter | catalogAndFiltering, catalogVariants |
| US12 | Five supported sort options | CatalogService.sort, ProductSorter, SortOption | catalogAndFiltering, catalogVariants |
| US13 | Active categories with valid names | CatalogService.activeCategories, Category | catalogAndFiltering, customerCatalogMenu |
| US14 | Active products of existing category; empty result | CatalogService.productsInCategory | catalogAndFiltering, customerCatalogMenu |
| US15 | Add product, combine quantities, respect stock | CartService.addProduct, ShoppingCart | cartsAndOwnership |
| US16 | Own authenticated cart and server-calculated total | CartService.view, ShoppingCart.total | cartsAndOwnership |
| US17 | Change own quantity, 1 to available stock | CartService.changeQuantity | cartsAndOwnership |
| US18 | Remove existing own item | CartService.removeProduct | cartsAndOwnership |
| US19 | Clear own cart; zero items and total | CartService.clear, ShoppingCart.clear | cartsAndOwnership |
| US20 | Checkout, nonempty owned cart, current stock and price | OrderService.beginCheckout, confirmCheckout, InventoryService.reserve | checkoutAndPayment, atomicCheckoutReservation, checkoutUsesCurrentPrice |
| US21 | Choose own shipping address | OrderService.selectShippingAddress, User.requireAddress | checkoutAndPayment |
| US22 | Server-computed immutable final amount | Order.amount, OrderService.myOrder, OrderMenu.checkout | checkoutAndPayment, checkoutUsesCurrentPrice |
| US23 | Pay server amount; cannot pay paid order twice | PaymentService.requestPayment, verifyGatewayResult | checkoutAndPayment, gatewayVerificationAndRetry |
| US24 | Failed attempt; unpaid order; retry when eligible | PaymentService.verifyGatewayResult, requestPayment | gatewayVerificationAndRetry, deferredGatewayReconciliation |
| US25 | Trusted verification; exact amount; no duplicate confirmation | PaymentService.verifyGatewayResult, PaymentGateway | gatewayVerificationAndRetry, deferredGatewayReconciliation |
| US26 | Customer order history with statuses | OrderService.myOrders | checkoutAndPayment |
| US27 | Own existing order details and snapshots | OrderService.myOrder, OrderView | checkoutAndPayment, integrityAndIsolation |
| US28 | Admin-only current stock, nonnegative | InventoryService.viewInventory | inventoryReviewsAndAdmin |
| US29 | Admin-only stock changes, audit, no negative stock | InventoryService.adjustStock, stockHistory, Product.adjustStock | inventoryReviewsAndAdmin, reservationReleaseBoundaries |
| US30 | Purchased product, nonempty bounded review, authenticated buyer | ReviewService.submitReview, Review | inventoryReviewsAndAdmin |
| US31 | Purchased product and rating 1–5 | ReviewService.rateProduct, Rating | inventoryReviewsAndAdmin |
| US32 | Valid reviews, no sensitive author details | ReviewService.reviewsForProduct, ReviewView | inventoryReviewsAndAdmin |
| US33 | Admin product creation with valid category, name, price and stock | CatalogService.createProduct, ProductDraft | catalogAndFiltering |
| US34 | Admin product edit with validation | CatalogService.editProduct, ProductUpdate | catalogAndFiltering, integrityAndIsolation |
| US35 | Admin deactivate; prevent purchase; preserve historical orders | CatalogService.deactivateProduct, requireAvailableProduct, OrderLine | catalogAndFiltering, integrityAndIsolation |
| US36 | Admin view/filter orders, exclude sensitive payment data | OrderService.allOrders, administrativeOrder, OrderView | inventoryReviewsAndAdmin |

Extra existing scenarios check cancellation, stock reservation capacity, recovery token expiry, delayed settlement, payment refresh, and model invariants. No new external dependencies are introduced. The first-phase in-memory behavior and demonstration-only gateway remain intentional limitations.
