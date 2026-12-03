package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.service.CatalogService.ProductView;
import java.time.Clock;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Composition root shared by tests and CLI, without third-party frameworks. */
public final class StoreApplication {
    private final AccountService accounts;
    private final CatalogService catalog;
    private final CartService carts;
    private final InventoryService inventory;
    private final OrderService orders;
    private final PaymentService payments;
    private final ReviewService reviews;
    private final PaymentGateway gateway;

    public StoreApplication() {
        this(Clock.systemUTC());
    }

    public StoreApplication(Clock clock) {
        this(clock, new SimulatedPaymentGateway());
    }

    public StoreApplication(Clock clock, PaymentGateway gateway) {
        Objects.requireNonNull(clock, "clock");
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        InMemoryStore store = new InMemoryStore();
        AccessControl access = new AccessControl(store);
        PasswordHasher hasher = new Pbkdf2PasswordHasher();
        RecoveryService recovery = new RecoveryService(store, clock, access, hasher);
        accounts = new AccountService(store, clock, access, hasher, recovery);
        // The sandbox administrator is seeded only during initial composition.
        accounts.bootstrapAdministrator("Demo Administrator", "admin@demo.local", "AdminPass123");
        ProductSorter sorter = new ProductSorter(Map.of(
                SortOption.PRICE_ASCENDING, Comparator.comparing(ProductView::price),
                SortOption.PRICE_DESCENDING, Comparator.comparing(ProductView::price).reversed(),
                SortOption.NEWEST, Comparator.comparing(ProductView::createdAt).reversed(),
                SortOption.MOST_POPULAR, Comparator.comparingLong(ProductView::unitsSold).reversed(),
                SortOption.HIGHEST_RATED, Comparator.comparingDouble(ProductView::averageRating).reversed()));
        catalog = new CatalogService(store, clock, access, sorter);
        carts = new CartService(store, access, catalog);
        inventory = new InventoryService(store, clock, access, catalog);
        orders = new OrderService(store, clock, access, carts, inventory, catalog);
        payments = new PaymentService(store, clock, orders, inventory, gateway);
        reviews = new ReviewService(store, clock, access, catalog);
    }

    public AccountService accounts() {
        return accounts;
    }

    public CatalogService catalog() {
        return catalog;
    }

    public CartService carts() {
        return carts;
    }

    public InventoryService inventory() {
        return inventory;
    }

    public OrderService orders() {
        return orders;
    }

    public PaymentService payments() {
        return payments;
    }

    public ReviewService reviews() {
        return reviews;
    }

    /** Gives the terminal access to settlement controls only for its sandbox gateway. */
    public Optional<SimulatedPaymentGateway> sandboxGateway() {
        return gateway instanceof SimulatedPaymentGateway simulator
                ? Optional.of(simulator) : Optional.empty();
    }
}
