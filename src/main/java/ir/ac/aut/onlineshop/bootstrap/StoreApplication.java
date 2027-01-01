package ir.ac.aut.onlineshop.bootstrap;

import ir.ac.aut.onlineshop.controller.ConsoleApp;
import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.repository.CartRepository;
import ir.ac.aut.onlineshop.repository.CategoryRepository;
import ir.ac.aut.onlineshop.repository.InventoryChangeRepository;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.PaymentRepository;
import ir.ac.aut.onlineshop.repository.ProductRepository;
import ir.ac.aut.onlineshop.repository.RatingRepository;
import ir.ac.aut.onlineshop.repository.RecoveryChallengeRepository;
import ir.ac.aut.onlineshop.repository.ReviewRepository;
import ir.ac.aut.onlineshop.repository.SessionRepository;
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
import ir.ac.aut.onlineshop.service.AccessControl;
import ir.ac.aut.onlineshop.service.AccountService;
import ir.ac.aut.onlineshop.service.CartService;
import ir.ac.aut.onlineshop.service.CatalogService;
import ir.ac.aut.onlineshop.service.CatalogService.ProductView;
import ir.ac.aut.onlineshop.service.InventoryService;
import ir.ac.aut.onlineshop.service.OrderService;
import ir.ac.aut.onlineshop.service.PasswordHasher;
import ir.ac.aut.onlineshop.service.PaymentGateway;
import ir.ac.aut.onlineshop.service.PaymentService;
import ir.ac.aut.onlineshop.service.Pbkdf2PasswordHasher;
import ir.ac.aut.onlineshop.service.ProductSorter;
import ir.ac.aut.onlineshop.service.RecoveryService;
import ir.ac.aut.onlineshop.service.ReviewService;
import ir.ac.aut.onlineshop.service.SimulatedPaymentGateway;
import java.time.Clock;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Composition root, the only place that knows concrete classes.
 * It creates ONE instance of each repository implementation, passes the same instance to
 * every service that reads or writes that data, and hands the services to the controllers.
 */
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

        // Repository layer: one shared in-memory instance per kind of data.
        UserRepository userRepository = new InMemoryUserRepository();
        SessionRepository sessionRepository = new InMemorySessionRepository();
        RecoveryChallengeRepository challengeRepository = new InMemoryRecoveryChallengeRepository();
        CategoryRepository categoryRepository = new InMemoryCategoryRepository();
        ProductRepository productRepository = new InMemoryProductRepository();
        CartRepository cartRepository = new InMemoryCartRepository();
        OrderRepository orderRepository = new InMemoryOrderRepository();
        PaymentRepository paymentRepository = new InMemoryPaymentRepository();
        ReviewRepository reviewRepository = new InMemoryReviewRepository();
        RatingRepository ratingRepository = new InMemoryRatingRepository();
        InventoryChangeRepository inventoryRepository = new InMemoryInventoryChangeRepository();

        // Service layer: each service receives the repository contracts it needs.
        AccessControl access = new AccessControl(userRepository, sessionRepository);
        PasswordHasher hasher = new Pbkdf2PasswordHasher();
        RecoveryService recovery = new RecoveryService(userRepository, sessionRepository,
                challengeRepository, clock, access, hasher);
        accounts = new AccountService(userRepository, sessionRepository, cartRepository,
                clock, access, hasher, recovery);
        // The sandbox administrator is seeded only during initial composition.
        accounts.bootstrapAdministrator("Demo Administrator", "admin@demo.local", "AdminPass123");
        ProductSorter sorter = new ProductSorter(Map.of(
                SortOption.PRICE_ASCENDING, Comparator.comparing(ProductView::price),
                SortOption.PRICE_DESCENDING, Comparator.comparing(ProductView::price).reversed(),
                SortOption.NEWEST, Comparator.comparing(ProductView::createdAt).reversed(),
                SortOption.MOST_POPULAR, Comparator.comparingLong(ProductView::unitsSold).reversed(),
                SortOption.HIGHEST_RATED, Comparator.comparingDouble(ProductView::averageRating).reversed()));
        catalog = new CatalogService(categoryRepository, productRepository, ratingRepository,
                reviewRepository, orderRepository, inventoryRepository, clock, access, sorter);
        carts = new CartService(cartRepository, access, catalog);
        inventory = new InventoryService(productRepository, orderRepository, inventoryRepository,
                clock, access, catalog);
        orders = new OrderService(orderRepository, paymentRepository, clock, access, carts,
                inventory, catalog);
        payments = new PaymentService(paymentRepository, clock, orders, inventory, gateway);
        reviews = new ReviewService(reviewRepository, ratingRepository, orderRepository, clock,
                access, catalog);
    }

    /**
     * Controller layer: builds the console controllers on top of the services. A new console
     * is created per call so that it reads the standard input current at that moment.
     */
    public ConsoleApp newConsole() {
        return new ConsoleApp(accounts, catalog, carts, inventory, orders, payments, reviews,
                sandboxGateway());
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
