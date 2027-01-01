package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Category;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Package-private in-memory implementation detail, NOT an independent architectural layer. */
final class InMemoryStore implements AccessControlData, AccountData, RecoveryData, CartData,
        CatalogData, InventoryData, OrderData, PaymentData, ReviewData {
    private final Map<String, User> users = new LinkedHashMap<>();
    private final Map<String, Session> sessions = new LinkedHashMap<>();
    private final Map<String, Category> categories = new LinkedHashMap<>();
    private final Map<String, Product> products = new LinkedHashMap<>();
    private final Map<String, ShoppingCart> carts = new LinkedHashMap<>();
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final Map<String, PaymentAttempt> payments = new LinkedHashMap<>();
    private final Map<String, Review> reviews = new LinkedHashMap<>();
    private final Map<String, Rating> ratings = new LinkedHashMap<>();
    private final List<InventoryChange> changes = new ArrayList<>();
    private final Map<String, RecoveryChallenge> recoveryChallenges = new LinkedHashMap<>();

    @Override
    public ShoppingCart findCart(String key) {
        return carts.get(key);
    }

    @Override
    public void saveCart(ShoppingCart value) {
        carts.put(value.ownerId(), value);
    }

    @Override
    public Category findCategory(String key) {
        return categories.get(key);
    }

    @Override
    public void saveCategory(Category value) {
        categories.put(value.id(), value);
    }

    @Override
    public List<Category> listCategories() {
        return List.copyOf(categories.values());
    }

    @Override
    public void appendInventoryChange(InventoryChange change) {
        changes.add(change);
    }

    @Override
    public List<InventoryChange> listInventoryChanges() {
        return List.copyOf(changes);
    }

    @Override
    public Order findOrder(String key) {
        return orders.get(key);
    }

    @Override
    public void saveOrder(Order value) {
        orders.put(value.id(), value);
    }

    @Override
    public List<Order> listOrders() {
        return List.copyOf(orders.values());
    }

    @Override
    public PaymentAttempt findPayment(String key) {
        return payments.get(key);
    }

    @Override
    public void savePayment(PaymentAttempt value) {
        payments.put(value.gatewayReference(), value);
    }

    @Override
    public List<PaymentAttempt> listPayments() {
        return List.copyOf(payments.values());
    }

    @Override
    public Product findProduct(String key) {
        return products.get(key);
    }

    @Override
    public void saveProduct(Product value) {
        products.put(value.id(), value);
    }

    @Override
    public List<Product> listProducts() {
        return List.copyOf(products.values());
    }

    @Override
    public void saveRating(Rating value) {
        ratings.put(value.customerId() + ":" + value.productId(), value);
    }

    @Override
    public List<Rating> listRatings() {
        return List.copyOf(ratings.values());
    }

    @Override
    public RecoveryChallenge findChallenge(String key) {
        return recoveryChallenges.get(key);
    }

    @Override
    public void saveChallenge(RecoveryChallenge value) {
        recoveryChallenges.put(value.token(), value);
    }

    @Override
    public void removeChallengesForUser(String userId) {
        recoveryChallenges.values().removeIf(challenge -> challenge.userId().equals(userId));
    }

    @Override
    public void saveReview(Review value) {
        reviews.put(value.id(), value);
    }

    @Override
    public List<Review> listReviews() {
        return List.copyOf(reviews.values());
    }

    @Override
    public Session findSession(String key) {
        return sessions.get(key);
    }

    @Override
    public void saveSession(Session value) {
        sessions.put(value.token(), value);
    }

    @Override
    public List<Session> listSessions() {
        return List.copyOf(sessions.values());
    }

    @Override
    public User findUser(String key) {
        return users.get(key);
    }

    @Override
    public void saveUser(User value) {
        users.put(value.id(), value);
    }

    @Override
    public List<User> listUsers() {
        return List.copyOf(users.values());
    }
}
