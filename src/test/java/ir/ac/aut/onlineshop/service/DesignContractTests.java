package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.model.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Executable contract checks for the phase-two design, separate from regression tests. */
public final class DesignContractTests {
    private static int checks;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-24T12:00:00Z"),
            ZoneOffset.UTC);

    private DesignContractTests() {
    }

    public static void main(String[] args) {
        repositoryContract();
        gatewaySubstitution();
        rejectedPaymentRequestRestoresStock();
        duplicateGatewayReferencePreservesAttempts();
        gatewayApprovalRequiresVerifiedAmount();
        sortingPolicy();
        passwordContract();
        System.out.println("PASS: 7 design scenarios; " + checks + " checks");
    }

    private static void repositoryContract() {
        InMemoryStore adapter = new InMemoryStore();
        AccountData writer = adapter;
        AccessControlData reader = adapter;
        User user = new User("u1", "Alice", "alice@test.local", null, "digest",
                Role.CUSTOMER, CLOCK.instant());
        check(reader.findUser("absent") == null);
        writer.saveUser(user);
        check(reader.findUser("u1") == user);
        check(writer.listUsers().size() == 1);
        List<User> snapshot = writer.listUsers();
        User another = new User("u2", "Bob", "bob@test.local", null, "digest",
                Role.CUSTOMER, CLOCK.instant());
        writer.saveUser(another);
        check(snapshot.size() == 1);
        check(writer.listUsers().size() == 2);
        expect(UnsupportedOperationException.class, () -> snapshot.add(another));
        writer.saveUser(user);
        check(writer.listUsers().size() == 2);
        user.deactivate();
        check(!reader.findUser("u1").isActive());
        Session session = new Session("s1", "u2", CLOCK.instant());
        writer.saveSession(session);
        check(reader.findSession("s1") == session);
        session.invalidate();
        check(!reader.findSession("s1").isActive());
    }

    private static void gatewaySubstitution() {
        SimulatedPaymentGateway simulated = new SimulatedPaymentGateway();
        ScriptedGateway scripted = new ScriptedGateway();
        checkGateway(simulated, ref -> simulated.simulateSettlement(ref, true));
        checkGateway(scripted, ref -> scripted.settle(ref));
    }

    private static void checkGateway(PaymentGateway gateway,
                                     java.util.function.Consumer<String> settle) {
        StoreApplication app = new StoreApplication(CLOCK, gateway);
        AccountService accounts = app.accounts();
        String admin = accounts.login("admin@demo.local", "AdminPass123");
        CatalogService catalog = app.catalog();
        CartService carts = app.carts();
        InventoryService inventory = app.inventory();
        OrderService orders = app.orders();
        PaymentService payments = app.payments();
        String category = catalog.createCategory(admin, "Books");
        String product = catalog.createProduct(admin, new ProductDraft("Book", "Design", Money.of("20.50"),
                "Press", category, List.of(), 5));
        accounts.register("Alice", "alice@test.local", null, "Secret123");
        String customer = accounts.login("alice@test.local", "Secret123");
        String address = accounts.addAddress(customer, new AddressDetails("Alice", "+989111234567",
                "Iran", "Tehran", "Test street", "1234567890", "Home"), true);
        carts.addProduct(customer, product, 2);
        String order = orders.beginCheckout(customer);
        orders.selectShippingAddress(customer, order, address);
        orders.confirmCheckout(customer, order);
        PaymentService.PaymentView attempt = payments.requestPayment(customer, order);
        check(attempt.amount().equals(Money.of("41.00")));
        check(payments.verifyGatewayResult(attempt.gatewayReference()).status() == PaymentStatus.PENDING);
        expect(DomainException.class, () -> gateway.verify("unknown-reference"));
        settle.accept(attempt.gatewayReference());
        check(payments.verifyGatewayResult(attempt.gatewayReference()).status() == PaymentStatus.SUCCEEDED);
        check(orders.myOrder(customer, order).status() == OrderStatus.PAID);
        check(payments.verifyGatewayResult(attempt.gatewayReference()).status() == PaymentStatus.SUCCEEDED);
        check(inventory.viewInventory(admin).get(product) == 3);
    }

    private static void rejectedPaymentRequestRestoresStock() {
        ScriptedGateway gateway = new ScriptedGateway();
        StoreApplication app = new StoreApplication(CLOCK, gateway);
        String admin = app.accounts().login("admin@demo.local", "AdminPass123");
        String category = app.catalog().createCategory(admin, "Books");
        String product = app.catalog().createProduct(admin,
                new ProductDraft("Book", "Design", Money.of("20.50"), "Press", category,
                        List.of(), 5));
        app.accounts().register("Alice", "alice@test.local", null, "Secret123");
        String customer = app.accounts().login("alice@test.local", "Secret123");
        String address = app.accounts().addAddress(customer, new AddressDetails("Alice", "+989111234567",
                "Iran", "Tehran", "Test street", "1234567890", "Home"), true);
        String order = confirmOrder(app, customer, address, product);

        var checkoutAudit = app.inventory().stockHistory(admin, product);
        gateway.rejectNextRequest();
        expect(IllegalStateException.class, () -> app.payments().requestPayment(customer, order));
        check(app.inventory().viewInventory(admin).get(product) == 3);
        check(app.inventory().stockHistory(admin, product).equals(checkoutAudit));
        check(app.payments().paymentHistory(customer, order).isEmpty());

        var attempt = app.payments().requestPayment(customer, order);
        gateway.settle(attempt.gatewayReference(), false);
        check(app.payments().verifyGatewayResult(attempt.gatewayReference()).status() == PaymentStatus.FAILED);
        check(app.inventory().viewInventory(admin).get(product) == 5);
        var history = app.payments().paymentHistory(customer, order);
        int auditSize = app.inventory().stockHistory(admin, product).size();

        gateway.rejectNextRequest();
        expect(IllegalStateException.class, () -> app.payments().requestPayment(customer, order));
        check(app.inventory().viewInventory(admin).get(product) == 5);
        check(app.orders().myOrder(customer, order).status() == OrderStatus.PENDING_PAYMENT);
        check(app.payments().paymentHistory(customer, order).equals(history));
        var audit = app.inventory().stockHistory(admin, product);
        check(audit.size() == auditSize + 2);
        check(audit.get(auditSize).reason() == InventoryChangeReason.ORDER_RESERVATION);
        check(audit.get(auditSize + 1).reason() == InventoryChangeReason.FAILED_PAYMENT_RELEASE);

        var retry = app.payments().requestPayment(customer, order);
        check(!retry.gatewayReference().equals(attempt.gatewayReference()));
        check(retry.status() == PaymentStatus.PENDING);
        check(app.inventory().viewInventory(admin).get(product) == 3);
        check(app.payments().paymentHistory(customer, order).equals(List.of(history.get(0), retry)));
        gateway.settle(retry.gatewayReference());
        check(app.payments().verifyGatewayResult(retry.gatewayReference()).status() == PaymentStatus.SUCCEEDED);
        check(app.orders().myOrder(customer, order).status() == OrderStatus.PAID);
        check(app.inventory().viewInventory(admin).get(product) == 3);
    }

    private static void duplicateGatewayReferencePreservesAttempts() {
        ScriptedGateway gateway = new ScriptedGateway();
        StoreApplication app = new StoreApplication(CLOCK, gateway);
        String admin = app.accounts().login("admin@demo.local", "AdminPass123");
        String category = app.catalog().createCategory(admin, "Books");
        String product = app.catalog().createProduct(admin,
                new ProductDraft("Book", "Design", Money.of("20.50"), "Press", category,
                        List.of(), 10));
        app.accounts().register("Alice", "alice@test.local", null, "Secret123");
        String customer = app.accounts().login("alice@test.local", "Secret123");
        String address = app.accounts().addAddress(customer, new AddressDetails("Alice", "+989111234567",
                "Iran", "Tehran", "Test street", "1234567890", "Home"), true);
        String originalOrder = confirmOrder(app, customer, address, product);
        var original = app.payments().requestPayment(customer, originalOrder);
        String retryOrder = confirmOrder(app, customer, address, product);
        var declined = app.payments().requestPayment(customer, retryOrder);
        gateway.settle(declined.gatewayReference(), false);
        var failedAttempt = app.payments().verifyGatewayResult(declined.gatewayReference());
        check(failedAttempt.status() == PaymentStatus.FAILED);
        check(app.inventory().viewInventory(admin).get(product) == 8);

        gateway.repeatReferenceOnNextRequest(original.gatewayReference());
        expect(DomainException.class, () -> app.payments().requestPayment(customer, retryOrder));
        check(app.payments().paymentHistory(customer, originalOrder).equals(List.of(original)));
        check(app.payments().paymentHistory(customer, retryOrder).equals(List.of(failedAttempt)));
        check(app.inventory().viewInventory(admin).get(product) == 8);
        check(app.payments().refreshMyPayment(customer, originalOrder, original.gatewayReference())
                .equals(original));

        var retry = app.payments().requestPayment(customer, retryOrder);
        check(!retry.gatewayReference().equals(original.gatewayReference()));
        check(retry.status() == PaymentStatus.PENDING);
        check(app.payments().paymentHistory(customer, retryOrder).equals(List.of(failedAttempt, retry)));
        check(app.inventory().viewInventory(admin).get(product) == 6);
    }

    private static String confirmOrder(
            StoreApplication app, String customer, String address, String product) {
        app.carts().addProduct(customer, product, 2);
        String order = app.orders().beginCheckout(customer);
        app.orders().selectShippingAddress(customer, order, address);
        app.orders().confirmCheckout(customer, order);
        return order;
    }

    private static void gatewayApprovalRequiresVerifiedAmount() {
        ScriptedGateway gateway = new ScriptedGateway();
        StoreApplication app = new StoreApplication(CLOCK, gateway);
        String admin = app.accounts().login("admin@demo.local", "AdminPass123");
        String category = app.catalog().createCategory(admin, "Books");
        String product = app.catalog().createProduct(admin,
                new ProductDraft("Book", "Design", Money.of("20.50"), "Press", category,
                        List.of(), 10));
        app.accounts().register("Alice", "alice@test.local", null, "Secret123");
        String customer = app.accounts().login("alice@test.local", "Secret123");
        String address = app.accounts().addAddress(customer, new AddressDetails("Alice", "+989111234567",
                "Iran", "Tehran", "Test street", "1234567890", "Home"), true);
        String order = confirmOrder(app, customer, address, product);
        var attempt = app.payments().requestPayment(customer, order);

        gateway.settle(attempt.gatewayReference());
        gateway.omitVerifiedAmountOnNextRead();
        expect(DomainException.class, () -> app.payments().verifyGatewayResult(attempt.gatewayReference()));
        check(app.payments().paymentHistory(customer, order).equals(List.of(attempt)));
        check(app.orders().myOrder(customer, order).status() == OrderStatus.PENDING_PAYMENT);
        check(app.inventory().viewInventory(admin).get(product) == 8);

        check(app.payments().verifyGatewayResult(attempt.gatewayReference()).status() == PaymentStatus.SUCCEEDED);
        check(app.orders().myOrder(customer, order).status() == OrderStatus.PAID);
        check(app.inventory().viewInventory(admin).get(product) == 8);
    }

    private static void sortingPolicy() {
        StoreApplication app = new StoreApplication(CLOCK);
        String admin = app.accounts().login("admin@demo.local", "AdminPass123");
        String category = app.catalog().createCategory(admin, "Books");
        app.catalog().createProduct(admin, new ProductDraft("A", "One", Money.of("10"), "P", category, List.of(), 2));
        app.catalog().createProduct(admin, new ProductDraft("B", "Two", Money.of("20"), "P", category, List.of(), 2));
        List<CatalogService.ProductView> products = app.catalog().browse();
        ProductSorter byName = new ProductSorter(Map.of(SortOption.NEWEST,
                Comparator.comparing(CatalogService.ProductView::name)));
        ProductSorter reverse = new ProductSorter(Map.of(SortOption.NEWEST,
                Comparator.comparing(CatalogService.ProductView::name).reversed()));
        check(byName.sort(products, SortOption.NEWEST).get(0).name().equals("A"));
        check(reverse.sort(products, SortOption.NEWEST).get(0).name().equals("B"));
        check(products.get(0).name().equals("A"));
        expect(UnsupportedOperationException.class, () -> byName.sort(products, SortOption.NEWEST).clear());
        expect(IllegalArgumentException.class, () -> byName.sort(products, SortOption.PRICE_ASCENDING));
    }

    private static void passwordContract() {
        PasswordHasher hasher = new Pbkdf2PasswordHasher();
        String hash = hasher.hash("Secret123");
        check(!hash.equals("Secret123"));
        check(hasher.verify("Secret123", hash));
        check(!hasher.verify("WrongPassword", hash));
        check(!hasher.verify("Secret123", "invalid"));
        check(!hasher.verify(null, hash));
        expect(IllegalArgumentException.class, () -> hasher.hash("short"));
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Design check failed: " + (checks + 1));
        }
        checks++;
    }

    private static void expect(Class<? extends Throwable> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable failure) {
            check(type.isInstance(failure));
            return;
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    /** Alternative test implementation of the same gateway contract. */
    private static final class ScriptedGateway implements PaymentGateway {
        private final Map<String, Money> amounts = new java.util.LinkedHashMap<>();
        private final Map<String, Boolean> settled = new java.util.HashMap<>();
        private boolean rejectNextRequest;
        private String repeatedReference;
        private boolean omitVerifiedAmount;

        void omitVerifiedAmountOnNextRead() {
            omitVerifiedAmount = true;
        }

        void repeatReferenceOnNextRequest(String reference) {
            repeatedReference = reference;
        }

        void rejectNextRequest() {
            rejectNextRequest = true;
        }

        @Override
        public String request(String orderId, Money amount) {
            java.util.Objects.requireNonNull(orderId);
            java.util.Objects.requireNonNull(amount);
            if (rejectNextRequest) {
                rejectNextRequest = false;
                throw new IllegalStateException("Gateway rejected request");
            }
            if (repeatedReference != null) {
                String reference = repeatedReference;
                repeatedReference = null;
                return reference;
            }
            String reference = "scripted-" + amounts.size();
            amounts.put(reference, amount);
            return reference;
        }

        @Override
        public GatewayResult verify(String reference) {
            Money amount = amounts.get(reference);
            if (amount == null) {
                throw new DomainException("Unknown payment reference");
            }
            if (omitVerifiedAmount) {
                omitVerifiedAmount = false;
                return new GatewayResult(true, true, null);
            }
            Boolean approved = settled.get(reference);
            boolean done = approved != null;
            return new GatewayResult(done, Boolean.TRUE.equals(approved), done ? amount : Money.ZERO);
        }

        void settle(String reference) {
            settle(reference, true);
        }

        void settle(String reference, boolean approved) {
            verify(reference);
            settled.put(reference, approved);
        }
    }
}
