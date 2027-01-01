package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.CartRepository;
import ir.ac.aut.onlineshop.repository.DataAccessException;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.UserRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryCartRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryCategoryRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryInventoryChangeRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryOrderRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryPaymentRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryProductRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryRatingRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryRecoveryChallengeRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryReviewRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemorySessionRepository;
import ir.ac.aut.onlineshop.repository.memory.InMemoryUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service-layer tests. Each service is built by constructor injection from repository
 * contracts, so a test can hand it an in-memory repository, a recording one or one whose
 * data store fails.
 */
public final class ServiceLayerTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"),
            ZoneOffset.UTC);
    private static int checks;
    private static int scenarios;

    private ServiceLayerTests() {
    }

    public static void main(String[] args) {
        run("CartService: owner-only commands saved through CartRepository",
                ServiceLayerTests::cartServiceSavesThroughRepository);
        run("CartService: stock and availability rules", ServiceLayerTests::cartServiceRules);
        run("OrderService: checkout needs a delivery address",
                ServiceLayerTests::checkoutRequiresAddress);
        run("AccountService: registration issues a recovery code without a session",
                ServiceLayerTests::registrationWithRecoveryCode);
        run("Shared repository instance: stock change seen by every service",
                ServiceLayerTests::sharedRepositoryInstance);
        run("Data access failure is not treated as 'not found'",
                ServiceLayerTests::dataAccessFailurePropagates);
        System.out.println("PASS: " + scenarios + " service scenarios; " + checks + " checks");
    }

    private static void cartServiceSavesThroughRepository() {
        RecordingCartRepository carts = new RecordingCartRepository();
        Store store = new Store(new InMemoryUserRepository(), carts, new InMemoryOrderRepository());
        String admin = store.seedAdministrator();
        String product = store.product(admin, "Book", "20.00", 5);
        String customer = store.customer("alice@test.local", true);
        int before = carts.saves;
        store.carts.addProduct(customer, product, 2);
        check(carts.saves == before + 1);
        store.carts.changeQuantity(customer, product, 3);
        check(carts.saves == before + 2);
        check(store.carts.view(customer).total().equals(Money.of("60.00")));
        store.carts.removeProduct(customer, product);
        store.carts.clear(customer);
        check(carts.saves == before + 4);
        check(store.carts.view(customer).items().isEmpty());
        expect(DomainException.class, () -> store.carts.view(admin));
        expect(DomainException.class, () -> store.carts.view("no-session"));
    }

    private static void cartServiceRules() {
        Store store = new Store();
        String admin = store.seedAdministrator();
        String product = store.product(admin, "Book", "20.00", 3);
        String customer = store.customer("alice@test.local", true);
        expect(DomainException.class, () -> store.carts.addProduct(customer, product, 4));
        expect(DomainException.class, () -> store.carts.addProduct(customer, product, 0));
        expect(DomainException.class, () -> store.carts.addProduct(customer, "missing", 1));
        store.carts.addProduct(customer, product, 2);
        expect(DomainException.class, () -> store.carts.addProduct(customer, product, 2));
        expect(DomainException.class, () -> store.carts.changeQuantity(customer, product, 4));
        store.catalog.deactivateProduct(admin, product);
        expect(DomainException.class, () -> store.carts.changeQuantity(customer, product, 1));
    }

    private static void checkoutRequiresAddress() {
        Store store = new Store();
        String admin = store.seedAdministrator();
        String product = store.product(admin, "Book", "20.00", 3);
        String customer = store.customer("alice@test.local", false);
        store.carts.addProduct(customer, product, 1);
        DomainException noAddress = expect(DomainException.class,
                () -> store.orders.beginCheckout(customer));
        check(noAddress.getMessage().equals("Add a delivery address before checkout"));
        check(store.orders.myOrders(customer).isEmpty());
        String address = store.accounts.addAddress(customer, address("Alice"), true);
        String order = store.orders.beginCheckout(customer);
        store.orders.selectShippingAddress(customer, order, address);
        check(store.orders.confirmCheckout(customer, order).status() == OrderStatus.PENDING_PAYMENT);
    }

    private static void registrationWithRecoveryCode() {
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        InMemoryUserRepository users = new InMemoryUserRepository();
        Store store = new Store(users, sessions, new InMemoryCartRepository(),
                new InMemoryOrderRepository());
        AccountService.Registration registration = store.accounts.registerWithRecoveryCode(
                "Carol", "carol@test.local", null, "CarolPass1");
        check(sessions.findByUserId(registration.userId()).isEmpty());
        check(users.findById(registration.userId()).isPresent());
        String authorization = store.accounts.startRecovery("carol@test.local",
                registration.recoveryCode());
        store.accounts.completeRecovery(authorization, "CarolPass2");
        check(!store.accounts.login("carol@test.local", "CarolPass2").isBlank());
        expect(DomainException.class, () -> store.accounts.registerWithRecoveryCode(
                "Other", "CAROL@test.local", null, "OtherPass1"));
    }

    private static void sharedRepositoryInstance() {
        Store store = new Store();
        String admin = store.seedAdministrator();
        String product = store.product(admin, "Book", "20.00", 3);
        store.inventory.adjustStock(admin, product, 7);
        check(store.catalog.productDetails(product).stock() == 10);
        check(store.inventory.viewInventory(admin).get(product) == 10);
        check(store.inventory.stockHistory(admin, product).size() == 2);
    }

    private static void dataAccessFailurePropagates() {
        FailingUsers users = new FailingUsers();
        FailingOrders orders = new FailingOrders();
        Store store = new Store(users, new InMemoryCartRepository(), orders);
        String admin = store.seedAdministrator();
        String customer = store.customer("alice@test.local", true);

        users.failing = true;
        // A failed lookup must not become "Invalid login credentials".
        expect(DataAccessException.class, () -> store.accounts.login("alice@test.local",
                "Secret123"));
        expect(DataAccessException.class, () -> store.accounts.register("Bob",
                "bob@test.local", null, "Secret456"));
        users.failing = false;

        orders.failing = true;
        // A failed lookup must not become "Order not found".
        expect(DataAccessException.class, () -> store.orders.myOrder(customer, "o-1"));
        expect(DataAccessException.class, () -> store.orders.allOrders(admin, null));
        orders.failing = false;
        expect(DomainException.class, () -> store.orders.myOrder(customer, "o-1"));
    }

    private static AddressDetails address(String recipient) {
        return new AddressDetails(recipient, "+989111234567", "Iran", "Tehran",
                "Test St 10", "1234567890", "Home");
    }

    /** Builds the services by hand, the same way the composition root does. */
    private static final class Store {
        final AccountService accounts;
        final CatalogService catalog;
        final CartService carts;
        final InventoryService inventory;
        final OrderService orders;

        Store() {
            this(new InMemoryUserRepository(), new InMemoryCartRepository(),
                    new InMemoryOrderRepository());
        }

        Store(UserRepository users, CartRepository cartRepository, OrderRepository orderRepository) {
            this(users, new InMemorySessionRepository(), cartRepository, orderRepository);
        }

        Store(UserRepository users, InMemorySessionRepository sessions,
              CartRepository cartRepository, OrderRepository orderRepository) {
            InMemoryProductRepository products = new InMemoryProductRepository();
            InMemoryInventoryChangeRepository audit = new InMemoryInventoryChangeRepository();
            InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
            AccessControl access = new AccessControl(users, sessions);
            PasswordHasher hasher = new Pbkdf2PasswordHasher();
            RecoveryService recovery = new RecoveryService(users, sessions,
                    new InMemoryRecoveryChallengeRepository(), CLOCK, access, hasher);
            accounts = new AccountService(users, sessions, cartRepository, CLOCK, access, hasher,
                    recovery);
            ProductSorter sorter = new ProductSorter(Map.of(SortOption.NEWEST,
                    Comparator.comparing(CatalogService.ProductView::createdAt)));
            catalog = new CatalogService(new InMemoryCategoryRepository(), products,
                    new InMemoryRatingRepository(), new InMemoryReviewRepository(),
                    orderRepository, audit, CLOCK, access, sorter);
            carts = new CartService(cartRepository, access, catalog);
            inventory = new InventoryService(products, orderRepository, audit, CLOCK, access,
                    catalog);
            orders = new OrderService(orderRepository, payments, CLOCK, access, carts, inventory,
                    catalog);
        }

        String seedAdministrator() {
            accounts.bootstrapAdministrator("Admin", "admin@test.local", "AdminPass123");
            return accounts.login("admin@test.local", "AdminPass123");
        }

        String product(String admin, String name, String price, int stock) {
            String category = catalog.createCategory(admin, name + " category");
            return catalog.createProduct(admin, new ProductDraft(name, "Description",
                    Money.of(price), "Brand", category, List.of(), stock));
        }

        String customer(String email, boolean withAddress) {
            accounts.register("Customer", email, null, "Secret123");
            String session = accounts.login(email, "Secret123");
            if (withAddress) {
                accounts.addAddress(session, address("Customer"), true);
            }
            return session;
        }
    }

    private static final class RecordingCartRepository implements CartRepository {
        private final InMemoryCartRepository delegate = new InMemoryCartRepository();
        private int saves;

        @Override
        public Optional<ShoppingCart> findByOwnerId(String ownerId) {
            return delegate.findByOwnerId(ownerId);
        }

        @Override
        public void save(ShoppingCart cart) {
            saves++;
            delegate.save(cart);
        }
    }

    private static final class FailingUsers implements UserRepository {
        private final InMemoryUserRepository delegate = new InMemoryUserRepository();
        private boolean failing;

        private void guard() {
            if (failing) {
                throw new DataAccessException("User store is unreachable");
            }
        }

        @Override
        public Optional<User> findById(String userId) {
            guard();
            return delegate.findById(userId);
        }

        @Override
        public Optional<User> findByEmail(String email) {
            guard();
            return delegate.findByEmail(email);
        }

        @Override
        public Optional<User> findByPhone(String phone) {
            guard();
            return delegate.findByPhone(phone);
        }

        @Override
        public Optional<User> findByContact(String emailOrPhone) {
            guard();
            return delegate.findByContact(emailOrPhone);
        }

        @Override
        public void save(User user) {
            guard();
            delegate.save(user);
        }
    }

    private static final class FailingOrders implements OrderRepository {
        private final InMemoryOrderRepository delegate = new InMemoryOrderRepository();
        private boolean failing;

        private void guard() {
            if (failing) {
                throw new DataAccessException("Order store is unreachable");
            }
        }

        @Override
        public Optional<Order> findById(String orderId) {
            guard();
            return delegate.findById(orderId);
        }

        @Override
        public List<Order> findByCustomerId(String customerId) {
            guard();
            return delegate.findByCustomerId(customerId);
        }

        @Override
        public List<Order> findAll() {
            guard();
            return delegate.findAll();
        }

        @Override
        public List<Order> findByStatus(OrderStatus status) {
            guard();
            return delegate.findByStatus(status);
        }

        @Override
        public List<Order> findWithReservedStock() {
            guard();
            return delegate.findWithReservedStock();
        }

        @Override
        public void save(Order order) {
            guard();
            delegate.save(order);
        }
    }

    private static void run(String name, Runnable scenario) {
        scenario.run();
        scenarios++;
        System.out.println("PASS: " + name);
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Service check failed: " + (checks + 1));
        }
        checks++;
    }

    private static <T extends Throwable> T expect(Class<T> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable failure) {
            check(type.isInstance(failure));
            return type.cast(failure);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }
}
