package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.User;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Only buyers with PAID orders can submit reviews or ratings. */
public final class ReviewService {
    private final ReviewData data;
    private final Clock clock;
    private final AccessControl access;
    private final CatalogService catalog;

    ReviewService(ReviewData data, Clock clock, AccessControl access, CatalogService catalog) {
        this.data = data;
        this.clock = clock;
        this.access = access;
        this.catalog = catalog;
    }

    public String submitReview(String sessionToken, String productId, String text) {
        User customer = eligibleBuyer(sessionToken, productId);
        Review review = new Review(
                UUID.randomUUID().toString(), productId, customer.id(), text, clock.instant());
        data.saveReview(review);
        return review.id();
    }

    public void rateProduct(String sessionToken, String productId, int score) {
        User customer = eligibleBuyer(sessionToken, productId);
        Rating rating = new Rating(customer.id(), productId, score, clock.instant());
        data.saveRating(rating);
    }

    public List<ReviewView> reviewsForProduct(String productId) {
        catalog.productDetails(productId);
        return data.listReviews().stream().filter(r -> r.productId().equals(productId))
                .map(r -> new ReviewView(r.id(), r.text(), r.createdAt(), "Verified buyer"))
                .toList();
    }

    private User eligibleBuyer(String sessionToken, String productId) {
        User customer = access.requireCustomer(sessionToken);
        catalog.requireProduct(productId);
        boolean purchased = data.listOrders().stream()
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
