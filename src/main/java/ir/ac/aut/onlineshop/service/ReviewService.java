package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.RatingRepository;
import ir.ac.aut.onlineshop.repository.ReviewRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Only buyers with PAID orders can submit reviews or ratings. */
public final class ReviewService {
    private final ReviewRepository reviews;
    private final RatingRepository ratings;
    private final OrderRepository orders;
    private final Clock clock;
    private final AccessControl access;
    private final CatalogService catalog;

    public ReviewService(ReviewRepository reviews, RatingRepository ratings,
                         OrderRepository orders, Clock clock, AccessControl access,
                         CatalogService catalog) {
        this.reviews = Objects.requireNonNull(reviews, "reviews");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.access = Objects.requireNonNull(access, "access");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    public String submitReview(String sessionToken, String productId, String text) {
        User customer = eligibleBuyer(sessionToken, productId);
        Review review = new Review(
                UUID.randomUUID().toString(), productId, customer.id(), text, clock.instant());
        reviews.save(review);
        return review.id();
    }

    public void rateProduct(String sessionToken, String productId, int score) {
        User customer = eligibleBuyer(sessionToken, productId);
        Rating rating = new Rating(customer.id(), productId, score, clock.instant());
        ratings.save(rating);
    }

    public List<ReviewView> reviewsForProduct(String productId) {
        catalog.productDetails(productId);
        return reviews.findByProductId(productId).stream()
                .map(r -> new ReviewView(r.id(), r.text(), r.createdAt(), "Verified buyer"))
                .toList();
    }

    private User eligibleBuyer(String sessionToken, String productId) {
        User customer = access.requireCustomer(sessionToken);
        catalog.requireProduct(productId);
        boolean purchased = orders.findByCustomerId(customer.id()).stream()
                .filter(order -> order.status() == OrderStatus.PAID)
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
