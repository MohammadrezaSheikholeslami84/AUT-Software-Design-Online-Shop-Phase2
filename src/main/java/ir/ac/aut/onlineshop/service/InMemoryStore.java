package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Category;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Package-private in-memory implementation detail, NOT an independent architectural layer. */
final class InMemoryStore {
    final Map<String, User> users = new LinkedHashMap<>();
    final Map<String, Session> sessions = new LinkedHashMap<>();
    final Map<String, Category> categories = new LinkedHashMap<>();
    final Map<String, Product> products = new LinkedHashMap<>();
    final Map<String, ShoppingCart> carts = new LinkedHashMap<>();
    final Map<String, Order> orders = new LinkedHashMap<>();
    final Map<String, PaymentAttempt> payments = new LinkedHashMap<>();
    final Map<String, Review> reviews = new LinkedHashMap<>();
    final Map<String, Rating> ratings = new LinkedHashMap<>();
    final List<InventoryChange> changes = new ArrayList<>();
    final Map<String, RecoveryChallenge> recoveryChallenges = new LinkedHashMap<>();
    final Clock clock;

    InMemoryStore(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    String nextId() {
        return UUID.randomUUID().toString();
    }
}
