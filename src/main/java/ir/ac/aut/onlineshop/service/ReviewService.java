package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.User;
import java.time.Instant;
import java.util.List;

/** Only buyers with PAID orders can submit reviews or ratings. */
public final class ReviewService {
    private final InMemoryStore store;
    private final AccessControl access;
    private final CatalogService catalog;

    ReviewService(InMemoryStore store, AccessControl access, CatalogService catalog) {
        this.store = store;
        this.access = access;
        this.catalog = catalog;
    }

    public String submitReview(String sessionToken, String productId, String text) {
        User customer = eligibleBuyer(sessionToken, productId);
        Review review = new Review(
                store.nextId(), productId, customer.id(), text, store.clock.instant());
        store.reviews.put(review.id(), review);
        return review.id();
    }

    public void rateProduct(String sessionToken, String productId, int score) {
        User customer = eligibleBuyer(sessionToken, productId);
        Rating rating = new Rating(customer.id(), productId, score, store.clock.instant());
        store.ratings.put(customer.id() + ":" + productId, rating);
    }

    public List<ReviewView> reviewsForProduct(String productId) {
        catalog.productDetails(productId);
        return store.reviews.values().stream().filter(r -> r.productId().equals(productId))
                .map(r -> new ReviewView(r.id(), r.text(), r.createdAt(), "Verified buyer"))
                .toList();
    }

    private User eligibleBuyer(String sessionToken, String productId) {
        User customer = access.requireCustomer(sessionToken);
        catalog.requireProduct(productId);
        boolean purchased = store.orders.values().stream()
                .filter(order -> order.customerId().equals(customer.id())
                        && order.status() == OrderStatus.PAID)
                .flatMap(order -> order.lines().stream())
                .anyMatch(line -> line.productId().equals(productId));
        if (!purchased) {
            throw new DomainException(
                    "Only customers who purchased this product may review or rate it");
        }
        return customer;
    }

    public record ReviewView(String id, String text, Instant createdAt, String authorLabel) {
    }
}
