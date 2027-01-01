package ir.ac.aut.onlineshop;

import ir.ac.aut.onlineshop.bootstrap.StoreApplication;
import ir.ac.aut.onlineshop.controller.ConsoleApp;
import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.CartLine;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.OrderLine;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.ProductFilter;
import ir.ac.aut.onlineshop.model.ProductUpdate;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.service.SimulatedPaymentGateway;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/** Dependency-free executable acceptance checks covering US01-US36 and error paths. */
public final class AcceptanceTests {
    private static int assertions;
    private static int scenarios;

    public static void main(String[] args) {
        // Model classes are initialized after this line, so their checkRep assertions
        // run even when the JVM was started without -ea (for example by mvn test).
        AcceptanceTests.class.getClassLoader().setDefaultAssertionStatus(true);
        run("US01-US07 identity, recovery, addresses", AcceptanceTests::identityAndAddresses);
        run("US08-US14, US33-US35 product catalog", AcceptanceTests::catalogAndFiltering);
        run("US15-US19 carts and access control", AcceptanceTests::cartsAndOwnership);
        run("US20-US27 payment & order lifecycle", AcceptanceTests::checkoutAndPayment);
        run("US28-US32, US36 inventory & reviews & admin",
                AcceptanceTests::inventoryReviewsAndAdmin);
        run("US23-US25 payment mismatch, retries and idempotency",
                AcceptanceTests::gatewayVerificationAndRetry);
        run("Integrity: snapshot, negative input, oversell",
                AcceptanceTests::integrityAndIsolation);
        run("Domain modeling: entity identity, value equality, model invariants",
                AcceptanceTests::domainModelSemantics);
        run("CLI: signed-in category browsing and payment history access",
                AcceptanceTests::customerCatalogMenu);
        run("Catalog: all sort keys, rating filter, inactive category",
                AcceptanceTests::catalogVariants);
        run("US24-US25: delayed settlement, authenticated refresh, idempotency",
                AcceptanceTests::deferredGatewayReconciliation);
        run("US29: reservation capacity, complete failure release, overflow guards",
                AcceptanceTests::reservationReleaseBoundaries);
        run("US20: multi-product checkout must not partially reserve inventory",
                AcceptanceTests::atomicCheckoutReservation);
        run("US04: recovery token expiry, replacement, and one-time authorization",
                AcceptanceTests::recoveryExpiration);
        run("CLI: refresh an existing settled payment without a new charge",
                AcceptanceTests::paymentRefreshFromConsole);
        run("US29: paid orders consume reservations and preserve stock capacity",
                AcceptanceTests::paidOrderConsumesReservation);
        run("US20-US22: checkout charges the current product price",
                AcceptanceTests::checkoutUsesCurrentPrice);
        run("Order cancellation releases reserved stock (customer and administrator)",
                AcceptanceTests::orderCancellationReleasesStock);
        run("US04: recovery code replacement, isolation and one-time use",
                AcceptanceTests::recoveryCodeLifecycle);
        run("CLI: registration shows a recovery code that resets the password once",
                AcceptanceTests::consoleRegistrationAndRecovery);
        run("CLI: declining checkout cancels the draft and keeps the cart",
                AcceptanceTests::consoleDeclinedCheckoutCancelsDraft);
        run("CLI: enum choices work under different locales", AcceptanceTests::localeIndependentMenuOptions);
        System.out.println("PASS: " + scenarios + " scenarios; " + assertions + " assertions");
    }

    private static void run(String name, Runnable test) {
        test.run();
        scenarios++;
        System.out.println("PASS: " + name);
    }

    private static Fixture fixture() {
        SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();
        StoreApplication app = new StoreApplication(
                Clock.fixed(Instant.parse("2026-10-24T12:00:00Z"), ZoneOffset.UTC), gateway);
        String admin = app.accounts().login("admin@demo.local", "AdminPass123");
        String category = app.catalog().createCategory(admin, "Books");
        String product = app.catalog().createProduct(admin,
                new ProductDraft("Java Book", "Software design", Money.of("20.50"),
                        "Press", category, List.of("book.png"), 5));
        String alice = app.accounts().register("Alice", "alice@test.local", null, "Secret123");
        String bob = app.accounts().register("Bob", null, "+989121234567", "Secret456");
        String aliceSession = app.accounts().login("alice@test.local", "Secret123");
        String bobSession = app.accounts().login("+989121234567", "Secret456");
        String aliceAddress = app.accounts().addAddress(aliceSession,
                address("Alice", "Home"), true);
        String bobAddress = app.accounts().addAddress(bobSession,
                address("Bob", "Office"), true);
        return new Fixture(app, gateway, admin, category, product, alice, bob,
                aliceSession, bobSession, aliceAddress, bobAddress);
    }

    private static AddressDetails address(String recipient, String label) {
        return new AddressDetails(recipient, "+989111234567", "Iran", "Tehran",
                "Test St 10", "1234567890", label);
    }

    private static void identityAndAddresses() {
        Fixture f = fixture();
        equal("Alice", f.app.accounts().viewProfile(f.aliceSession).fullName());
        equal(null, f.app.accounts().viewProfile(f.bobSession).email());
        expect(DomainException.class, () -> f.app.accounts().login("alice@test.local",
                "wrongpass"));
        expect(DomainException.class, () -> f.app.accounts().register("A2",
                "alice@test.local", null, "Secret123"));
        expect(IllegalArgumentException.class, () -> f.app.accounts().register("X",
                "badmail", null, "Secret123"));
        expect(IllegalArgumentException.class, () -> f.app.accounts().register("X", null,
                null, "Secret123"));
        expect(IllegalArgumentException.class, () -> f.app.accounts().register("X",
                "x@test.local", null, "short"));
        f.app.accounts().updateProfile(f.aliceSession, "Alice Updated",
                "alice2@test.local", "+989111111111");
        equal("Alice Updated", f.app.accounts().viewProfile(f.aliceSession).fullName());
        equal("alice2@test.local", f.app.accounts().viewProfile(f.aliceSession).email());
        expect(DomainException.class, () -> f.app.accounts().updateProfile(f.aliceSession,
                "Alice", null, "+989121234567"));
        String secondAddress = f.app.accounts().addAddress(f.aliceSession, address("A",
                "Second"), false);
        equal(2, f.app.accounts().addresses(f.aliceSession).size());
        f.app.accounts().setDefaultAddress(f.aliceSession, secondAddress);
        check(f.app.accounts().addresses(f.aliceSession).stream()
                .filter(address -> address.isDefaultAddress()).count() == 1);
        f.app.accounts().updateAddress(f.aliceSession, secondAddress, address("A", "New"));
        equal("New", f.app.accounts().addresses(f.aliceSession).get(1).details().label());
        f.app.accounts().removeAddress(f.aliceSession, secondAddress);
        check(f.app.accounts().addresses(f.aliceSession).get(0).isDefaultAddress());
        expect(DomainException.class, () -> f.app.accounts().removeAddress(f.bobSession,
                f.aliceAddress));
        expect(DomainException.class, () -> f.app.accounts().startRecovery(
                "alice2@test.local", "no-code-issued-yet"));
        String code = f.app.accounts().issueRecoveryCode(f.aliceSession);
        expect(DomainException.class, () -> f.app.accounts().startRecovery(
                "alice2@test.local", "wrong-code"));
        expect(DomainException.class, () -> f.app.accounts().startRecovery(
                "+989121234567", code));
        String token = f.app.accounts().startRecovery("alice2@test.local", code);
        f.app.accounts().completeRecovery(token, "UpdatedSecret123");
        expect(DomainException.class, () -> f.app.accounts().completeRecovery(token,
                "UpdatedSecret123"));
        expect(DomainException.class, () -> f.app.accounts().viewProfile(f.aliceSession));
        expect(DomainException.class, () -> f.app.accounts().login("alice2@test.local",
                "Secret123"));
        expect(DomainException.class, () -> f.app.accounts().startRecovery(
                "alice2@test.local", code));
        String newSession = f.app.accounts().login("alice2@test.local", "UpdatedSecret123");
        f.app.accounts().logout(newSession);
        expect(DomainException.class, () -> f.app.accounts().viewProfile(newSession));
    }

    private static void catalogAndFiltering() {
        Fixture f = fixture();
        equal(1, f.app.catalog().activeCategories().size());
        equal(1, f.app.catalog().browse().size());
        equal("Java Book", f.app.catalog().productDetails(f.product).name());
        equal(1, f.app.catalog().search("software").size());
        equal(0, f.app.catalog().search("Unknown item").size());
        expect(IllegalArgumentException.class, () -> f.app.catalog().search("X".repeat(101)));
        expect(DomainException.class, () -> f.app.catalog().createCategory(f.aliceSession,
                "Electronics"));
        expect(DomainException.class, () -> f.app.catalog().createProduct(f.aliceSession,
                new ProductDraft("X", "", Money.ZERO, "", f.category, List.of(), 1)));
        expect(IllegalArgumentException.class, () -> new ProductFilter(null,
                Money.of("30"), Money.of("10"), null, null, false));
        expect(IllegalArgumentException.class, () -> new ProductFilter(null,
                null, null, null, 6, false));
        expect(DomainException.class, () -> f.app.catalog().productsInCategory("missing"));
        equal(1, f.app.catalog().productsInCategory(f.category).size());
        equal(1, f.app.catalog().filter(new ProductFilter(f.category,
                Money.of("15"), Money.of("25"), "Press", null, true)).size());
        equal(0, f.app.catalog().filter(new ProductFilter(f.category,
                null, Money.of("1"), null, null, false)).size());
        String other = f.app.catalog().createProduct(f.admin,
                new ProductDraft("Algorithms", "", Money.of("12.00"), "Press", f.category,
                        List.of(), 0));
        equal(other, f.app.catalog().sort(f.app.catalog().browse(),
                SortOption.PRICE_ASCENDING).get(0).id());
        equal(f.product, f.app.catalog().sort(f.app.catalog().browse(),
                SortOption.PRICE_DESCENDING).get(0).id());
        equal(1, f.app.catalog().filter(new ProductFilter(null, null, null, null, null,
                true)).size());
        f.app.catalog().editProduct(f.admin, other,
                new ProductUpdate("Algorithms II", "Updated", Money.of("15.00"),
                        "Press", f.category, List.of("new.png")));
        equal("Algorithms II", f.app.catalog().productDetails(other).name());
        f.app.catalog().deactivateProduct(f.admin, other);
        equal(1, f.app.catalog().browse().size());
        expect(DomainException.class, () -> f.app.catalog().productDetails(other));
    }

    private static void cartsAndOwnership() {
        Fixture f = fixture();
        expect(DomainException.class, () -> f.app.carts().view(null));
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        equal(1, f.app.carts().view(f.aliceSession).items().size());
        equal(3, f.app.carts().view(f.aliceSession).items().get(0).quantity());
        equal(Money.of("61.50"), f.app.carts().view(f.aliceSession).total());
        expect(DomainException.class, () -> f.app.carts().addProduct(f.aliceSession, f.product, 3));
        expect(DomainException.class, () -> f.app.carts().changeQuantity(f.aliceSession,
                f.product, 0));
        expect(DomainException.class, () -> f.app.carts().changeQuantity(f.aliceSession,
                f.product, 6));
        f.app.carts().changeQuantity(f.aliceSession, f.product, 4);
        equal(4, f.app.carts().view(f.aliceSession).items().get(0).quantity());
        equal(0, f.app.carts().view(f.bobSession).items().size());
        expect(DomainException.class, () -> f.app.carts().removeProduct(f.bobSession, f.product));
        f.app.carts().removeProduct(f.aliceSession, f.product);
        equal(Money.ZERO, f.app.carts().view(f.aliceSession).total());
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        f.app.carts().clear(f.aliceSession);
        equal(0, f.app.carts().view(f.aliceSession).items().size());
        equal(Money.ZERO, f.app.carts().view(f.aliceSession).total());
    }

    private static void checkoutAndPayment() {
        Fixture f = fixture();
        expect(DomainException.class, () -> f.app.orders().beginCheckout(f.aliceSession));
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        String draft = f.app.orders().beginCheckout(f.aliceSession);
        equal(OrderStatus.DRAFT, f.app.orders().myOrder(f.aliceSession, draft).status());
        expect(DomainException.class, () -> f.app.orders().myOrder(f.bobSession, draft));
        expect(DomainException.class, () -> f.app.orders().selectShippingAddress(f.aliceSession,
                draft, f.bobAddress));
        expect(DomainException.class, () -> f.app.orders().confirmCheckout(f.aliceSession, draft));
        f.app.orders().selectShippingAddress(f.aliceSession, draft, f.aliceAddress);
        equal(Money.of("41.00"), f.app.orders().myOrder(f.aliceSession, draft).amount());
        equal(OrderStatus.PENDING_PAYMENT, f.app.orders().confirmCheckout(f.aliceSession,
                draft).status());
        equal(3, f.app.inventory().viewInventory(f.admin).get(f.product));
        equal(Money.ZERO, f.app.carts().view(f.aliceSession).total());
        expect(DomainException.class, () -> f.app.orders().confirmCheckout(f.aliceSession, draft));
        var attempt = f.app.payments().requestPayment(f.aliceSession, draft);
        equal(Money.of("41.00"), attempt.amount());
        equal(attempt.id(), f.app.payments().requestPayment(f.aliceSession, draft).id());
        equal(PaymentStatus.PENDING,
                f.app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
        f.gateway.simulateSettlement(attempt.gatewayReference(), true);
        equal(PaymentStatus.SUCCEEDED,
                f.app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
        equal(PaymentStatus.SUCCEEDED,
                f.app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
        equal(OrderStatus.PAID, f.app.orders().myOrder(f.aliceSession, draft).status());
        equal("Home", f.app.orders().myOrder(f.aliceSession, draft).address().label());
        equal(1, f.app.orders().myOrders(f.aliceSession).size());
        equal(0, f.app.orders().myOrders(f.bobSession).size());
        expect(DomainException.class, () -> f.app.payments().requestPayment(f.aliceSession, draft));
        equal(1, f.app.payments().paymentHistory(f.aliceSession, draft).size());
        expect(DomainException.class, () -> f.app.payments().paymentHistory(f.bobSession, draft));
    }

    private static void inventoryReviewsAndAdmin() {
        Fixture f = fixture();
        expect(DomainException.class, () -> f.app.inventory().viewInventory(f.aliceSession));
        expect(DomainException.class, () -> f.app.inventory().adjustStock(f.aliceSession,
                f.product, 1));
        expect(DomainException.class, () -> f.app.inventory().adjustStock(f.admin, f.product, -6));
        f.app.inventory().adjustStock(f.admin, f.product, 2);
        equal(7, f.app.inventory().viewInventory(f.admin).get(f.product));
        equal(InventoryChangeReason.ADMIN_ADJUSTMENT,
                f.app.inventory().stockHistory(f.admin, f.product).get(1).reason());
        expect(DomainException.class, () -> f.app.reviews().submitReview(f.aliceSession,
                f.product, "not bought"));
        expect(DomainException.class, () -> f.app.reviews().rateProduct(f.aliceSession,
                f.product, 5));
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        String order = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, order, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, order);
        var attempt = f.app.payments().requestPayment(f.aliceSession, order);
        f.gateway.simulateSettlement(attempt.gatewayReference(), true);
        f.app.payments().verifyGatewayResult(attempt.gatewayReference());
        expect(IllegalArgumentException.class, () ->
                f.app.reviews().submitReview(f.aliceSession, f.product, " "));
        expect(IllegalArgumentException.class, () ->
                f.app.reviews().submitReview(f.aliceSession, f.product, "x".repeat(1001)));
        String reviewId = f.app.reviews().submitReview(f.aliceSession, f.product,
                "Great educational resource");
        equal(reviewId, f.app.reviews().reviewsForProduct(f.product).get(0).id());
        equal("Verified buyer", f.app.reviews().reviewsForProduct(f.product).get(0).authorLabel());
        f.app.reviews().rateProduct(f.aliceSession, f.product, 4);
        equal(4.0, f.app.catalog().productDetails(f.product).averageRating());
        expect(IllegalArgumentException.class, () ->
                f.app.reviews().rateProduct(f.aliceSession, f.product, 6));
        f.app.reviews().rateProduct(f.aliceSession, f.product, 5);
        equal(5.0, f.app.catalog().productDetails(f.product).averageRating());
        equal(1, f.app.orders().allOrders(f.admin, OrderStatus.PAID).size());
        expect(DomainException.class, () -> f.app.orders().allOrders(f.aliceSession, null));
        equal(order, f.app.orders().administrativeOrder(f.admin, order).id());
        f.app.catalog().deactivateProduct(f.admin, f.product);
        equal("Java Book", f.app.orders().myOrder(f.aliceSession,
                order).items().get(0).productName());
        expect(DomainException.class, () -> f.app.carts().addProduct(f.bobSession, f.product, 1));
    }

    private static void gatewayVerificationAndRetry() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        String order = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, order, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, order);
        var attempt = f.app.payments().requestPayment(f.aliceSession, order);
        f.gateway.simulateSettlementWithAmount(attempt.gatewayReference(),
                true, Money.of("1.00"));
        equal(PaymentStatus.FAILED,
                f.app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
        equal(OrderStatus.PENDING_PAYMENT, f.app.orders().myOrder(f.aliceSession, order).status());
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        var second = f.app.payments().requestPayment(f.aliceSession, order);
        equal(3, f.app.inventory().viewInventory(f.admin).get(f.product));
        f.gateway.simulateSettlement(second.gatewayReference(), false);
        equal(PaymentStatus.FAILED,
                f.app.payments().verifyGatewayResult(second.gatewayReference()).status());
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        var third = f.app.payments().requestPayment(f.aliceSession, order);
        f.gateway.simulateSettlement(third.gatewayReference(), true);
        equal(PaymentStatus.SUCCEEDED,
                f.app.payments().verifyGatewayResult(third.gatewayReference()).status());
        equal(3, f.app.inventory().viewInventory(f.admin).get(f.product));
        equal(3, f.app.payments().paymentHistory(f.aliceSession, order).size());
        expect(DomainException.class, () ->
                f.gateway.simulateSettlement(third.gatewayReference(), true));
    }

    private static void integrityAndIsolation() {
        Fixture f = fixture();
        expect(IllegalArgumentException.class, () -> Money.of("-1"));
        expect(IllegalArgumentException.class, () -> new ProductDraft("", "", Money.ZERO,
                "", f.category, List.of(), 0));
        expect(IllegalArgumentException.class, () -> new ProductDraft("X", "", Money.ZERO,
                "", f.category, List.of(), -1));
        f.app.carts().addProduct(f.aliceSession, f.product, 3);
        expect(UnsupportedOperationException.class, () ->
                f.app.carts().view(f.aliceSession).items().clear());
        expect(UnsupportedOperationException.class, () ->
                f.app.catalog().productDetails(f.product).imageUrls().add("unsafe"));
        var copies = f.app.accounts().addresses(f.aliceSession);
        copies.get(0).update(address("Attacker", "Changed"));
        equal("Home", f.app.accounts().addresses(f.aliceSession).get(0).details().label());
        String aliceDraft = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, aliceDraft, f.aliceAddress);
        f.app.carts().addProduct(f.bobSession, f.product, 3);
        String bobDraft = f.app.orders().beginCheckout(f.bobSession);
        f.app.orders().selectShippingAddress(f.bobSession, bobDraft, f.bobAddress);
        f.app.orders().confirmCheckout(f.aliceSession, aliceDraft);
        expect(DomainException.class, () -> f.app.orders().confirmCheckout(f.bobSession, bobDraft));
        equal(OrderStatus.DRAFT, f.app.orders().myOrder(f.bobSession, bobDraft).status());
        equal(2, f.app.inventory().viewInventory(f.admin).get(f.product));
        expect(DomainException.class, () -> f.app.carts().addProduct(f.bobSession, f.product, 3));
        // A cart edit invalidates a stale checkout draft.
        f.app.carts().changeQuantity(f.bobSession, f.product, 1);
        expect(DomainException.class, () -> f.app.orders().confirmCheckout(f.bobSession, bobDraft));
    }

    /** Explicit regression checks for the course Domain Model slides (2-8, 12, 21). */
    private static void domainModelSemantics() {
        AddressDetails home = address("Alice", "Home");
        AddressDetails sameValue = address("Alice", "Home");
        equal(home, sameValue); // Value Objects compare their actual values.
        Address firstEntry = new Address("entry-a", home, true);
        Address secondEntry = new Address("entry-b", sameValue, false);
        check(!firstEntry.id().equals(secondEntry.id()));
        check(firstEntry != secondEntry); // Entries have independent lifecycles.
        firstEntry.update(address("Alice", "Office"));
        equal("Home", secondEntry.details().label());
        equal("Office", firstEntry.details().label());
        expect(IllegalArgumentException.class, () -> new Address(" ", home, false));
        expect(NullPointerException.class, () -> new Address("valid", null, false));

        User customer = new User("customer-1", "Alice", "alice@example.org", null,
                "precomputed-hash", Role.CUSTOMER, Instant.parse("2026-10-24T00:00:00Z"));
        customer.addAddress("entry-1", home, true);
        expect(DomainException.class, () -> customer.addAddress("entry-1", home, false));
        expect(IllegalArgumentException.class, () -> customer.updateProfile("Alice",
                "not-an-email", null));
        expect(IllegalArgumentException.class, () -> customer.updateProfile("Alice", null,
                "invalid-phone"));
        equal("alice@example.org", customer.email()); // Invalid changes are atomic.
        expect(IllegalArgumentException.class, () -> new User(" ", "Alice",
                "alice@example.org", null, "digest", Role.CUSTOMER,
                Instant.parse("2026-10-24T00:00:00Z")));

        expect(IllegalArgumentException.class, () ->
                new CartLine(" ", "Book", Money.ZERO, 1));
        expect(IllegalArgumentException.class, () ->
                new OrderLine("product-1", " ", Money.ZERO, 1));
        expect(IllegalArgumentException.class, () -> new InventoryChange("audit-1",
                "product-1", -3, -1, InventoryChangeReason.ORDER_RESERVATION,
                "order-1", Instant.parse("2026-10-24T00:00:00Z")));
        expect(IllegalArgumentException.class, () -> new AddressDetails("Alice", "not-phone",
                "Iran", "Tehran", "Street", "1234567890", "Home"));
        expect(IllegalArgumentException.class, () -> new PaymentAttempt(" ", "order-1",
                "reference-1", Money.ZERO, Instant.parse("2026-10-24T00:00:00Z")));
        PaymentAttempt payment = new PaymentAttempt("payment-1", "order-1",
                "reference-1", Money.ZERO, Instant.parse("2026-10-24T00:00:00Z"));
        expect(NullPointerException.class, () -> payment.finish(null));
        equal(PaymentStatus.PENDING, payment.status());
        Review one = new Review("review-1", "product-1", "alice", "A good book",
                Instant.parse("2026-10-24T00:00:00Z"));
        Review updated = new Review("review-1", "product-1", "alice", "A great book",
                Instant.parse("2026-10-25T00:00:00Z"));
        equal(one, updated); // Entity identity is the review ID, not the comment text.
    }

    private static void catalogVariants() {
        Clock tickingClock = new Clock() {
            private Instant current = Instant.parse("2026-10-24T00:00:00Z");

            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                Instant result = current;
                current = current.plusSeconds(1);
                return result;
            }
        };
        SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();
        StoreApplication app = new StoreApplication(tickingClock, gateway);
        String admin = app.accounts().login("admin@demo.local", "AdminPass123");
        String cat = app.catalog().createCategory(admin, "Books");
        String first = app.catalog().createProduct(admin,
                new ProductDraft("First", "", Money.of("25.00"), "Brand",
                        cat, List.of(), 5));
        String second = app.catalog().createProduct(admin,
                new ProductDraft("Second", "", Money.of("10.00"), "Brand",
                        cat, List.of(), 2));
        equal(second, app.catalog().sort(app.catalog().browse(), SortOption.NEWEST)
                .get(0).id());
        equal(second, app.catalog().sort(app.catalog().browse(), SortOption.PRICE_ASCENDING)
                .get(0).id());
        equal(first, app.catalog().sort(app.catalog().browse(), SortOption.PRICE_DESCENDING)
                .get(0).id());

        String customerId = app.accounts().register("Buyer", "buyer@test.local", null,
                "Secret123");
        String customer = app.accounts().login("buyer@test.local", "Secret123");
        String addressId = app.accounts().addAddress(customer, address("Buyer", "Home"), true);
        app.carts().addProduct(customer, first, 1);
        String orderId = app.orders().beginCheckout(customer);
        app.orders().selectShippingAddress(customer, orderId, addressId);
        app.orders().confirmCheckout(customer, orderId);
        var payment = app.payments().requestPayment(customer, orderId);
        gateway.simulateSettlement(payment.gatewayReference(), true);
        app.payments().verifyGatewayResult(payment.gatewayReference());
        app.reviews().rateProduct(customer, first, 5);
        equal(first, app.catalog().sort(app.catalog().browse(), SortOption.MOST_POPULAR)
                .get(0).id());
        equal(first, app.catalog().sort(app.catalog().browse(), SortOption.HIGHEST_RATED)
                .get(0).id());
        equal(first, app.catalog().filter(new ProductFilter(null, null, null, null,
                5, false)).get(0).id());
        check(app.catalog().filter(new ProductFilter(null, null, null, null,
                5, false)).size() == 1);
        app.catalog().deactivateCategory(admin, cat);
        equal(0, app.catalog().activeCategories().size());
        equal(0, app.catalog().browse().size());
        check(!customerId.isBlank());
    }

    private static void customerCatalogMenu() {
        Fixture f = fixture();
        InputStream oldInput = System.in;
        PrintStream oldOutput = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        String scriptedInput = "2\nalice@test.local\nSecret123\n14\n15\n"
                + f.category + "\n16\nmissing-order\n13\n0\n";
        try {
            System.setIn(new ByteArrayInputStream(scriptedInput.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            new ConsoleApp(f.app).run();
        } finally {
            System.setIn(oldInput);
            System.setOut(oldOutput);
        }
        String transcript = captured.toString(StandardCharsets.UTF_8);
        check(transcript.contains("14 Categories | 15 Category products"));
        check(transcript.contains("Books"));
        check(transcript.contains("Java Book"));
        check(transcript.contains("Order not found"));
        check(transcript.contains("Logged out"));
    }

    private static void deferredGatewayReconciliation() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        String orderId = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, orderId, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, orderId);
        var pending = f.app.payments().requestPayment(f.aliceSession, orderId);
        equal(PaymentStatus.PENDING,
                f.app.payments().refreshMyPayment(
                        f.aliceSession, orderId, pending.gatewayReference()).status());
        expect(DomainException.class, () -> f.app.payments().refreshMyPayment(
                f.bobSession, orderId, pending.gatewayReference()));
        expect(DomainException.class, () -> f.app.payments().refreshMyPayment(
                f.aliceSession, orderId, "not-a-gateway-reference"));
        f.gateway.simulateSettlement(pending.gatewayReference(), true);
        equal(PaymentStatus.SUCCEEDED,
                f.app.payments().refreshMyPayment(
                        f.aliceSession, orderId, pending.gatewayReference()).status());
        equal(OrderStatus.PAID, f.app.orders().myOrder(f.aliceSession, orderId).status());
        equal(PaymentStatus.SUCCEEDED,
                f.app.payments().refreshMyPayment(
                        f.aliceSession, orderId, pending.gatewayReference()).status());
        equal(1, f.app.payments().paymentHistory(f.aliceSession, orderId).size());
        equal(3, f.app.inventory().viewInventory(f.admin).get(f.product));
        expect(DomainException.class, () -> f.app.payments().requestPayment(
                f.aliceSession, orderId));
        expect(DomainException.class, () -> f.gateway
                .simulateSettlement(pending.gatewayReference(), true));
    }

    private static void reservationReleaseBoundaries() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        String orderId = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, orderId, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, orderId);
        equal(3, f.app.inventory().viewInventory(f.admin).get(f.product));
        // At most INT_MAX - 2 units may be available while 2 units are reserved.
        int safeIncrease = Integer.MAX_VALUE - 5;
        f.app.inventory().adjustStock(f.admin, f.product, safeIncrease);
        equal(Integer.MAX_VALUE - 2,
                f.app.inventory().viewInventory(f.admin).get(f.product));
        int auditBefore = f.app.inventory().stockHistory(f.admin, f.product).size();
        expect(DomainException.class, () -> f.app.inventory().adjustStock(
                f.admin, f.product, 1));
        equal(auditBefore, f.app.inventory().stockHistory(f.admin, f.product).size());
        var pending = f.app.payments().requestPayment(f.aliceSession, orderId);
        f.gateway.simulateSettlement(pending.gatewayReference(), false);
        equal(PaymentStatus.FAILED,
                f.app.payments().verifyGatewayResult(pending.gatewayReference()).status());
        equal(Integer.MAX_VALUE, f.app.inventory().viewInventory(f.admin).get(f.product));
        equal(auditBefore + 1, f.app.inventory().stockHistory(f.admin, f.product).size());
        equal(OrderStatus.PENDING_PAYMENT,
                f.app.orders().myOrder(f.aliceSession, orderId).status());
        expect(DomainException.class, () -> f.app.inventory().adjustStock(
                f.admin, f.product, 1));
        f.app.carts().addProduct(f.aliceSession, f.product, Integer.MAX_VALUE);
        expect(DomainException.class, () -> f.app.carts().addProduct(
                f.aliceSession, f.product, 1));
        equal(Integer.MAX_VALUE, f.app.inventory().viewInventory(f.admin).get(f.product));
    }

    private static void atomicCheckoutReservation() {
        Fixture f = fixture();
        String other = f.app.catalog().createProduct(f.admin,
                new ProductDraft("Other book", "", Money.of("30.00"), "Press",
                        f.category, List.of(), 1));
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        f.app.carts().addProduct(f.aliceSession, other, 1);
        String aliceDraft = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, aliceDraft, f.aliceAddress);
        f.app.carts().addProduct(f.bobSession, other, 1);
        String bobOrder = f.app.orders().beginCheckout(f.bobSession);
        f.app.orders().selectShippingAddress(f.bobSession, bobOrder, f.bobAddress);
        f.app.orders().confirmCheckout(f.bobSession, bobOrder);
        equal(0, f.app.inventory().viewInventory(f.admin).get(other));
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        int events = f.app.inventory().stockHistory(f.admin, f.product).size();
        expect(DomainException.class, () -> f.app.orders().confirmCheckout(
                f.aliceSession, aliceDraft));
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        equal(0, f.app.inventory().viewInventory(f.admin).get(other));
        equal(events, f.app.inventory().stockHistory(f.admin, f.product).size());
        equal(OrderStatus.DRAFT,
                f.app.orders().myOrder(f.aliceSession, aliceDraft).status());
        equal(2, f.app.carts().view(f.aliceSession).items().size());
    }

    private static void recoveryExpiration() {
        AtomicReference<Instant> now =
                new AtomicReference<>(Instant.parse("2026-10-25T10:00:00Z"));
        Clock clock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };
        StoreApplication app = new StoreApplication(clock);
        app.accounts().register("Alice", "alice@example.org", null, "Password123");
        String first = app.accounts().login("alice@example.org", "Password123");
        String code = app.accounts().issueRecoveryCode(first);
        String token = app.accounts().startRecovery("alice@example.org", code);
        now.set(now.get().plus(Duration.ofMinutes(15)));
        expect(DomainException.class, () -> app.accounts().completeRecovery(
                token, "NewPassword123"));
        String session = app.accounts().login("alice@example.org", "Password123");
        check(!session.isBlank());
        String freshToken = app.accounts().startRecovery("alice@example.org", code);
        app.accounts().completeRecovery(freshToken, "NewPassword123");
        expect(DomainException.class, () -> app.accounts().completeRecovery(
                freshToken, "AnotherPassword123"));
        expect(DomainException.class, () -> app.accounts().viewProfile(session));
        check(!app.accounts().login("alice@example.org", "NewPassword123").isBlank());
        expect(DomainException.class, () -> app.accounts().login(
                "alice@example.org", "Password123"));
    }

    private static void paymentRefreshFromConsole() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        String orderId = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, orderId, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, orderId);
        var pending = f.app.payments().requestPayment(f.aliceSession, orderId);
        f.gateway.simulateSettlement(pending.gatewayReference(), true);
        InputStream oldInput = System.in;
        PrintStream oldOutput = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        String scriptedInput = "2\nalice@test.local\nSecret123\n6\n2\n"
                + orderId + "\n" + pending.gatewayReference()
                + "\n16\n" + orderId + "\n13\n0\n";
        try {
            System.setIn(new ByteArrayInputStream(scriptedInput.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            new ConsoleApp(f.app).run();
        } finally {
            System.setIn(oldInput);
            System.setOut(oldOutput);
        }
        String transcript = captured.toString(StandardCharsets.UTF_8);
        check(transcript.contains("Refresh existing gateway result"));
        check(transcript.contains("Verified outcome: SUCCEEDED"));
        check(transcript.contains("status=SUCCEEDED"));
        equal(OrderStatus.PAID, f.app.orders().myOrder(f.aliceSession, orderId).status());
    }

    private static void paidOrderConsumesReservation() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        String orderId = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, orderId, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, orderId);
        var attempt = f.app.payments().requestPayment(f.aliceSession, orderId);
        f.gateway.simulateSettlement(attempt.gatewayReference(), true);
        equal(PaymentStatus.SUCCEEDED,
                f.app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
        equal(OrderStatus.PAID, f.app.orders().myOrder(f.aliceSession, orderId).status());
        equal(4, f.app.inventory().viewInventory(f.admin).get(f.product));
        f.app.inventory().adjustStock(f.admin, f.product, Integer.MAX_VALUE - 4);
        equal(Integer.MAX_VALUE, f.app.inventory().viewInventory(f.admin).get(f.product));
        expect(DomainException.class, () ->
                f.app.inventory().adjustStock(f.admin, f.product, 1));
    }

    private static void checkoutUsesCurrentPrice() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 2);
        equal(Money.of("41.00"), f.app.carts().view(f.aliceSession).total());
        // The administrator raises the price after the product is already in the cart.
        f.app.catalog().editProduct(f.admin, f.product, new ProductUpdate("Java Book",
                "Software design", Money.of("30.00"), "Press", f.category, List.of()));
        String order = f.app.orders().beginCheckout(f.aliceSession);
        equal(Money.of("60.00"), f.app.orders().myOrder(f.aliceSession, order).amount());
        equal(Money.of("30.00"),
                f.app.carts().view(f.aliceSession).items().get(0).unitPrice());
        // A price change between starting and confirming checkout is rejected.
        f.app.orders().selectShippingAddress(f.aliceSession, order, f.aliceAddress);
        f.app.catalog().editProduct(f.admin, f.product, new ProductUpdate("Java Book",
                "Software design", Money.of("10.00"), "Press", f.category, List.of()));
        expect(DomainException.class, () ->
                f.app.orders().confirmCheckout(f.aliceSession, order));
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        String retry = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, retry, f.aliceAddress);
        var confirmed = f.app.orders().confirmCheckout(f.aliceSession, retry);
        equal(Money.of("20.00"), confirmed.amount());
        equal(Money.of("20.00"),
                f.app.payments().requestPayment(f.aliceSession, retry).amount());
        // Adding more of a product records the current price for the whole line.
        f.app.carts().addProduct(f.bobSession, f.product, 1);
        f.app.catalog().editProduct(f.admin, f.product, new ProductUpdate("Java Book",
                "Software design", Money.of("12.00"), "Press", f.category, List.of()));
        f.app.carts().addProduct(f.bobSession, f.product, 1);
        String bobOrder = f.app.orders().beginCheckout(f.bobSession);
        equal(Money.of("24.00"), f.app.orders().myOrder(f.bobSession, bobOrder).amount());
        equal(Money.of("24.00"), f.app.carts().view(f.bobSession).total());
    }

    private static void orderCancellationReleasesStock() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 5);
        String order = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, order, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, order);
        equal(0, f.app.inventory().viewInventory(f.admin).get(f.product));
        expect(DomainException.class, () -> f.app.carts().addProduct(f.bobSession, f.product, 1));
        expect(DomainException.class, () -> f.app.orders().cancelMyOrder(f.bobSession, order));
        expect(DomainException.class, () ->
                f.app.orders().cancelOrderAsAdministrator(f.aliceSession, order));
        equal(OrderStatus.CANCELLED,
                f.app.orders().cancelMyOrder(f.aliceSession, order).status());
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        List<InventoryChange> history = f.app.inventory().stockHistory(f.admin, f.product);
        equal(InventoryChangeReason.ORDER_CANCELLATION_RELEASE,
                history.get(history.size() - 1).reason());
        expect(DomainException.class, () -> f.app.orders().cancelMyOrder(f.aliceSession, order));
        expect(DomainException.class, () -> f.app.payments().requestPayment(f.aliceSession, order));
        equal(1, f.app.orders().allOrders(f.admin, OrderStatus.CANCELLED).size());
        f.app.carts().addProduct(f.bobSession, f.product, 2);
        // Draft orders reserve nothing, so cancelling them leaves stock unchanged.
        String draft = f.app.orders().beginCheckout(f.bobSession);
        equal(OrderStatus.CANCELLED,
                f.app.orders().cancelMyOrder(f.bobSession, draft).status());
        expect(DomainException.class, () ->
                f.app.orders().selectShippingAddress(f.bobSession, draft, f.bobAddress));
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        // While a payment awaits the gateway the order cannot be cancelled.
        String bobOrder = f.app.orders().beginCheckout(f.bobSession);
        f.app.orders().selectShippingAddress(f.bobSession, bobOrder, f.bobAddress);
        f.app.orders().confirmCheckout(f.bobSession, bobOrder);
        var attempt = f.app.payments().requestPayment(f.bobSession, bobOrder);
        expect(DomainException.class, () ->
                f.app.orders().cancelOrderAsAdministrator(f.admin, bobOrder));
        f.gateway.simulateSettlement(attempt.gatewayReference(), false);
        equal(PaymentStatus.FAILED,
                f.app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        // After a failed payment the administrator can cancel the abandoned order.
        equal(OrderStatus.CANCELLED,
                f.app.orders().cancelOrderAsAdministrator(f.admin, bobOrder).status());
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        // A paid order cannot be cancelled.
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        String paid = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, paid, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, paid);
        var payment = f.app.payments().requestPayment(f.aliceSession, paid);
        f.gateway.simulateSettlement(payment.gatewayReference(), true);
        f.app.payments().verifyGatewayResult(payment.gatewayReference());
        expect(DomainException.class, () -> f.app.orders().cancelMyOrder(f.aliceSession, paid));
        equal(4, f.app.inventory().viewInventory(f.admin).get(f.product));
    }

    private static void recoveryCodeLifecycle() {
        Fixture f = fixture();
        String first = f.app.accounts().issueRecoveryCode(f.aliceSession);
        String second = f.app.accounts().issueRecoveryCode(f.aliceSession);
        check(!first.equals(second));
        check(second.length() >= 40);
        // Issuing a new code invalidates the previous code.
        expect(DomainException.class, () ->
                f.app.accounts().startRecovery("alice@test.local", first));
        String pending = f.app.accounts().startRecovery("alice@test.local", second);
        // Issuing another code also withdraws authorizations started with the old one.
        String third = f.app.accounts().issueRecoveryCode(f.aliceSession);
        expect(DomainException.class, () ->
                f.app.accounts().completeRecovery(pending, "NewSecret123"));
        // A code belongs to one account only; unknown contacts give the same error.
        expect(DomainException.class, () ->
                f.app.accounts().startRecovery("+989121234567", third));
        expect(DomainException.class, () ->
                f.app.accounts().startRecovery("nobody@test.local", third));
        expect(DomainException.class, () -> f.app.accounts().issueRecoveryCode(null));
        // Phone-only accounts can recover with their own code.
        String bobCode = f.app.accounts().issueRecoveryCode(f.bobSession);
        String bobToken = f.app.accounts().startRecovery("+989121234567", bobCode);
        // A too-short password is rejected and leaves the authorization usable.
        expect(IllegalArgumentException.class, () ->
                f.app.accounts().completeRecovery(bobToken, "short"));
        f.app.accounts().completeRecovery(bobToken, "BobNewSecret1");
        check(!f.app.accounts().login("+989121234567", "BobNewSecret1").isBlank());
        // The code itself is never part of the profile projection.
        check(!f.app.accounts().viewProfile(f.aliceSession).toString().contains(third));
        // The seeded administrator can also protect the account with a code.
        String adminCode = f.app.accounts().issueRecoveryCode(f.admin);
        check(!f.app.accounts().startRecovery("admin@demo.local", adminCode).isBlank());
    }

    private static void consoleRegistrationAndRecovery() {
        StoreApplication app = new StoreApplication();
        String registration = runConsole(app, "1\nCarol\ncarol@test.local\n\nCarolPass1\n0\n");
        check(registration.contains("Registered user: "));
        java.util.regex.Matcher code = java.util.regex.Pattern
                .compile("recovery code in a private location: (\\S+)").matcher(registration);
        check(code.find());
        // Registration must not leave a signed-in session behind.
        check(registration.contains("GUEST:"));
        String recovery = runConsole(app, "3\ncarol@test.local\nwrong-code\n"
                + "3\ncarol@test.local\n" + code.group(1) + "\nCarolPass2\n"
                + "3\ncarol@test.local\n" + code.group(1) + "\n"
                + "2\ncarol@test.local\nCarolPass2\n18\n13\n0\n");
        check(recovery.contains("Invalid recovery credentials"));
        check(recovery.contains("Password changed; sessions revoked and recovery code consumed"));
        check(recovery.indexOf("Invalid recovery credentials")
                != recovery.lastIndexOf("Invalid recovery credentials"));
        check(recovery.contains("Logged in successfully"));
        check(recovery.contains("NEW single-use recovery code"));
        expect(DomainException.class, () -> app.accounts().login("carol@test.local",
                "CarolPass1"));
    }

    private static void consoleDeclinedCheckoutCancelsDraft() {
        Fixture f = fixture();
        String transcript = runConsole(f.app, "2\nalice@test.local\nSecret123\n"
                + "4\n2\n" + f.product + "\n1\n"
                + "5\n" + f.aliceAddress + "\nn\n"
                + "7\nn\n13\n0\n");
        check(transcript.contains("Checkout cancelled; cart unchanged"));
        check(transcript.contains("| CANCELLED | 20.50"));
        var orders = f.app.orders().allOrders(f.admin, null);
        equal(1, orders.size());
        equal(OrderStatus.CANCELLED, orders.get(0).status());
        equal(5, f.app.inventory().viewInventory(f.admin).get(f.product));
        String again = f.app.accounts().login("alice@test.local", "Secret123");
        equal(Money.of("20.50"), f.app.carts().view(again).total());
    }

    private static void localeIndependentMenuOptions() {
        Fixture f = fixture();
        f.app.carts().addProduct(f.aliceSession, f.product, 1);
        String order = f.app.orders().beginCheckout(f.aliceSession);
        f.app.orders().selectShippingAddress(f.aliceSession, order, f.aliceAddress);
        f.app.orders().confirmCheckout(f.aliceSession, order);
        Locale original = Locale.getDefault();
        try {
            for (Locale locale : List.of(Locale.ROOT, Locale.forLanguageTag("tr-TR"))) {
                Locale.setDefault(locale);
                String output = runConsole(f.app, "6\n3\nprice_ascending\n"
                        + "2\nadmin@demo.local\nAdminPass123\n"
                        + "7\npending_payment\nn\nn\n"
                        + "7\ninvalid\n9\n0\n");
                check(output.contains("Java Book"));
                check(output.contains(order + " | PENDING_PAYMENT"));
                check(output.contains("OrderStatus.INVALID"));
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    private static String runConsole(StoreApplication app, String input) {
        InputStream oldInput = System.in;
        PrintStream oldOutput = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            new ConsoleApp(app).run();
        } finally {
            System.setIn(oldInput);
            System.setOut(oldOutput);
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    private static void check(boolean value) {
        assertions++;
        if (!value) {
            throw new AssertionError("Assertion #" + assertions + " failed");
        }
    }

    private static void equal(Object expected, Object actual) {
        assertions++;
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Assertion #" + assertions
                    + ": expected " + expected + " but got " + actual);
        }
    }

    private static void expect(Class<? extends Throwable> type, Runnable action) {
        assertions++;
        try {
            action.run();
        } catch (Throwable error) {
            if (type.isInstance(error)) {
                return;
            }
            throw new AssertionError("Expected " + type.getName() + " but got " + error, error);
        }
        throw new AssertionError("Expected exception " + type.getName());
    }

    private record Fixture(StoreApplication app, SimulatedPaymentGateway gateway,
                           String admin, String category,
                           String product, String aliceId, String bobId, String aliceSession,
                           String bobSession, String aliceAddress, String bobAddress) {
    }
}
