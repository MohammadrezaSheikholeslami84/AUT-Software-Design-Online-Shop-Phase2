package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.CartLine;
import ir.ac.aut.onlineshop.model.Category;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderLine;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.ProductFilter;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.CategoryRepository;
import ir.ac.aut.onlineshop.repository.DataAccessException;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.PaymentRepository;
import ir.ac.aut.onlineshop.repository.ProductRepository;
import ir.ac.aut.onlineshop.repository.UserRepository;
import java.time.Instant;
import java.util.List;

/**
 * Checks the documented repository contracts against the in-memory implementations:
 * empty results, successful writes, snapshots, query semantics and error signalling.
 */
public final class RepositoryContractTests {
    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static int checks;
    private static int scenarios;

    private RepositoryContractTests() {
    }

    public static void main(String[] args) {
        run("users: empty lookups, save/find, contact queries", RepositoryContractTests::users);
        run("sessions and recovery challenges", RepositoryContractTests::sessionsAndChallenges);
        run("categories: name lookup and snapshots", RepositoryContractTests::categories);
        run("products: keyword and attribute queries", RepositoryContractTests::products);
        run("carts: one per owner", RepositoryContractTests::carts);
        run("orders: customer, status and reservation queries", RepositoryContractTests::orders);
        run("payments: reference and order queries", RepositoryContractTests::payments);
        run("reviews, ratings and inventory audit", RepositoryContractTests::reviewsRatingsAudit);
        run("failure is not an empty result", RepositoryContractTests::failureIsNotEmpty);
        System.out.println("PASS: " + scenarios + " repository scenarios; " + checks + " checks");
    }

    private static void users() {
        UserRepository users = new InMemoryUserRepository();
        check(users.findById("missing").isEmpty());
        check(users.findById(null).isEmpty());
        check(users.findByContact(null).isEmpty());
        check(users.findByEmail(" ").isEmpty());
        User alice = user("u1", "Alice@Test.local", null);
        User bob = user("u2", null, "+989121234567");
        users.save(alice);
        users.save(bob);
        check(users.findById("u1").orElseThrow() == alice);
        check(users.findByEmail("  alice@test.LOCAL ").orElseThrow() == alice);
        check(users.findByPhone(" +989121234567 ").orElseThrow() == bob);
        check(users.findByContact("ALICE@test.local").orElseThrow() == alice);
        check(users.findByContact("+989121234567").orElseThrow() == bob);
        check(users.findByContact("nobody@test.local").isEmpty());
        // A managed entity changed through its domain methods and saved is observed again.
        alice.updateProfile("Alice", "alice@new.local", null);
        users.save(alice);
        check(users.findByEmail("alice@test.local").isEmpty());
        check(users.findByEmail("alice@new.local").orElseThrow() == alice);
        expect(NullPointerException.class, () -> users.save(null));
    }

    private static void sessionsAndChallenges() {
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        check(sessions.findByToken("none").isEmpty());
        check(sessions.findByUserId("u1").isEmpty());
        Session first = new Session("s1", "u1", NOW);
        Session second = new Session("s2", "u1", NOW);
        sessions.save(first);
        sessions.save(second);
        sessions.save(new Session("s3", "u2", NOW));
        check(sessions.findByUserId("u1").equals(List.of(first, second)));
        first.invalidate();
        sessions.save(first);
        check(!sessions.findByToken("s1").orElseThrow().isActive());
        expect(UnsupportedOperationException.class, () -> sessions.findByUserId("u1").clear());

        InMemoryRecoveryChallengeRepository challenges = new InMemoryRecoveryChallengeRepository();
        RecoveryChallenge challenge = new RecoveryChallenge("t1", "u1", NOW.plusSeconds(60));
        challenges.save(challenge);
        challenges.save(new RecoveryChallenge("t2", "u2", NOW.plusSeconds(60)));
        check(challenges.findByToken("t1").orElseThrow().equals(challenge));
        challenges.deleteByUserId("u1");
        check(challenges.findByToken("t1").isEmpty());
        check(challenges.findByToken("t2").isPresent());
        challenges.deleteByUserId("nobody");
        check(challenges.findByToken("t2").isPresent());
    }

    private static void categories() {
        CategoryRepository categories = new InMemoryCategoryRepository();
        check(categories.findAll().isEmpty());
        Category books = new Category("c1", "Books");
        categories.save(books);
        List<Category> snapshot = categories.findAll();
        categories.save(new Category("c2", "Games"));
        check(snapshot.size() == 1);
        check(categories.findAll().size() == 2);
        check(categories.findByName(" books ").orElseThrow() == books);
        check(categories.findByName("Music").isEmpty());
        categories.save(books);
        check(categories.findAll().get(0) == books);
        check(categories.findAll().size() == 2);
        expect(UnsupportedOperationException.class, () -> snapshot.add(books));
    }

    private static void products() {
        ProductRepository products = new InMemoryProductRepository();
        Product java = product("p1", "Java Book", "Software design", "Press", "20.50", "c1", 5);
        Product game = product("p2", "Chess", "Board game", "Toys", "9.00", "c2", 0);
        products.save(java);
        products.save(game);
        check(products.findById("p1").orElseThrow() == java);
        check(products.findById("p9").isEmpty());
        check(products.findByKeyword("").equals(List.of(java, game)));
        check(products.findByKeyword("  SOFTWARE ").equals(List.of(java)));
        check(products.findByKeyword("toys").equals(List.of(game)));
        check(products.findByKeyword("missing").isEmpty());
        check(products.findMatching(filter("c1", null, null, null, null, false))
                .equals(List.of(java)));
        check(products.findMatching(filter(null, "10", "30", null, null, false))
                .equals(List.of(java)));
        check(products.findMatching(filter(null, null, null, "toys", null, false))
                .equals(List.of(game)));
        check(products.findMatching(filter(null, null, null, null, null, true))
                .equals(List.of(java)));
        // Minimum rating is not a stored product attribute; the service applies it.
        check(products.findMatching(filter(null, null, null, null, 5, false)).size() == 2);
        java.deactivate();
        products.save(java);
        check(!products.findById("p1").orElseThrow().isActive());
        check(products.findAll().size() == 2);
    }

    private static void carts() {
        InMemoryCartRepository carts = new InMemoryCartRepository();
        check(carts.findByOwnerId("u1").isEmpty());
        ShoppingCart cart = new ShoppingCart("u1");
        carts.save(cart);
        cart.addProduct(product("p1", "Book", "", "B", "5.00", "c1", 3), 2);
        carts.save(cart);
        List<CartLine> lines = carts.findByOwnerId("u1").orElseThrow().lines();
        check(lines.size() == 1 && lines.get(0).quantity() == 2);
        check(carts.findByOwnerId(null).isEmpty());
    }

    private static void orders() {
        OrderRepository orders = new InMemoryOrderRepository();
        Order first = order("o1", "u1");
        Order second = order("o2", "u2");
        orders.save(first);
        orders.save(second);
        check(orders.findById("o1").orElseThrow() == first);
        check(orders.findById("none").isEmpty());
        check(orders.findByCustomerId("u1").equals(List.of(first)));
        check(orders.findByCustomerId("u3").isEmpty());
        check(orders.findAll().equals(List.of(first, second)));
        check(orders.findByStatus(OrderStatus.DRAFT).equals(List.of(first, second)));
        check(orders.findByStatus(OrderStatus.PAID).isEmpty());
        check(orders.findWithReservedStock().isEmpty());
        second.markStockReserved();
        orders.save(second);
        check(orders.findWithReservedStock().equals(List.of(second)));
    }

    private static void payments() {
        PaymentRepository payments = new InMemoryPaymentRepository();
        PaymentAttempt first = new PaymentAttempt("a1", "o1", "ref-1", Money.of("10.00"), NOW);
        PaymentAttempt second = new PaymentAttempt("a2", "o1", "ref-2", Money.of("10.00"), NOW);
        payments.save(first);
        payments.save(second);
        payments.save(new PaymentAttempt("a3", "o2", "ref-3", Money.of("5.00"), NOW));
        check(payments.findByGatewayReference("ref-2").orElseThrow() == second);
        check(payments.findByGatewayReference("ref-9").isEmpty());
        check(payments.findByOrderId("o1").equals(List.of(first, second)));
        check(payments.findByOrderId("o9").isEmpty());
        first.finish(PaymentStatus.FAILED);
        payments.save(first);
        check(payments.findByOrderIdAndStatus("o1", PaymentStatus.PENDING).equals(List.of(second)));
        check(payments.findByOrderIdAndStatus("o1", PaymentStatus.FAILED).equals(List.of(first)));
        check(payments.findByOrderIdAndStatus("o1", PaymentStatus.SUCCEEDED).isEmpty());
    }

    private static void reviewsRatingsAudit() {
        InMemoryReviewRepository reviews = new InMemoryReviewRepository();
        check(reviews.countByProductId("p1") == 0);
        Review review = new Review("r1", "p1", "u1", "Useful", NOW);
        reviews.save(review);
        reviews.save(new Review("r2", "p2", "u1", "Fine", NOW));
        check(reviews.findByProductId("p1").equals(List.of(review)));
        check(reviews.countByProductId("p1") == 1);

        InMemoryRatingRepository ratings = new InMemoryRatingRepository();
        ratings.save(new Rating("u1", "p1", 2, NOW));
        ratings.save(new Rating("u2", "p1", 4, NOW));
        ratings.save(new Rating("u1", "p1", 5, NOW.plusSeconds(1)));
        List<Rating> forProduct = ratings.findByProductId("p1");
        check(forProduct.size() == 2);
        check(forProduct.get(0).score() == 5);
        check(ratings.findByProductId("p2").isEmpty());

        InMemoryInventoryChangeRepository audit = new InMemoryInventoryChangeRepository();
        InventoryChange created = change("i1", "p1", 5, 5, InventoryChangeReason.CREATE_PRODUCT);
        InventoryChange sold = change("i2", "p1", -2, 3, InventoryChangeReason.ORDER_RESERVATION);
        audit.append(created);
        audit.append(change("i3", "p2", 1, 1, InventoryChangeReason.CREATE_PRODUCT));
        audit.append(sold);
        check(audit.findByProductId("p1").equals(List.of(created, sold)));
        check(audit.findByProductId("p9").isEmpty());
    }

    /** A failed read is reported by an exception, never by the empty result. */
    private static void failureIsNotEmpty() {
        UserRepository unreachable = new UnreachableUsers();
        expect(DataAccessException.class, () -> unreachable.findById("u1"));
        expect(DataAccessException.class, () -> unreachable.findByContact("a@b.c"));
        check(new InMemoryUserRepository().findById("u1").isEmpty());
    }

    private static final class UnreachableUsers implements UserRepository {
        @Override
        public java.util.Optional<User> findById(String userId) {
            throw new DataAccessException("User store is unreachable");
        }

        @Override
        public java.util.Optional<User> findByEmail(String email) {
            throw new DataAccessException("User store is unreachable");
        }

        @Override
        public java.util.Optional<User> findByPhone(String phone) {
            throw new DataAccessException("User store is unreachable");
        }

        @Override
        public java.util.Optional<User> findByContact(String emailOrPhone) {
            throw new DataAccessException("User store is unreachable");
        }

        @Override
        public void save(User user) {
            throw new DataAccessException("User store is unreachable");
        }
    }

    private static User user(String id, String email, String phone) {
        return new User(id, "Name " + id, email, phone, "digest", Role.CUSTOMER, NOW);
    }

    private static Product product(String id, String name, String description, String brand,
                                   String price, String categoryId, int stock) {
        return new Product(id, new ProductDraft(name, description, Money.of(price), brand,
                categoryId, List.of(), stock), NOW);
    }

    private static ProductFilter filter(String category, String min, String max, String brand,
                                        Integer rating, boolean inStock) {
        return new ProductFilter(category, min == null ? null : Money.of(min),
                max == null ? null : Money.of(max), brand, rating, inStock);
    }

    private static Order order(String id, String customerId) {
        Product book = product("p-" + id, "Book", "", "B", "5.00", "c1", 3);
        ShoppingCart cart = new ShoppingCart(customerId);
        cart.addProduct(book, 1);
        return new Order(id, customerId, cart.lines().stream().map(OrderLine::fromCartLine).toList(),
                NOW);
    }

    private static InventoryChange change(String id, String productId, int delta, int after,
                                          InventoryChangeReason reason) {
        return new InventoryChange(id, productId, delta, after, reason, "admin", NOW);
    }

    private static void run(String name, Runnable scenario) {
        scenario.run();
        scenarios++;
        System.out.println("PASS: " + name);
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Repository check failed: " + (checks + 1));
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
}
