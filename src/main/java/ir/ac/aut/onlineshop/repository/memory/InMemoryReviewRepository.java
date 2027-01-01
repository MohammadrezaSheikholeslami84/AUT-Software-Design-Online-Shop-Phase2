package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.Review;
import ir.ac.aut.onlineshop.repository.ReviewRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Reviews keyed by ID. */
public final class InMemoryReviewRepository implements ReviewRepository {
    private final Map<String, Review> reviews = new LinkedHashMap<>();

    @Override
    public List<Review> findByProductId(String productId) {
        return reviews.values().stream()
                .filter(review -> review.productId().equals(productId))
                .toList();
    }

    @Override
    public long countByProductId(String productId) {
        return reviews.values().stream()
                .filter(review -> review.productId().equals(productId))
                .count();
    }

    @Override
    public void save(Review review) {
        Objects.requireNonNull(review, "review");
        reviews.put(review.id(), review);
    }
}
