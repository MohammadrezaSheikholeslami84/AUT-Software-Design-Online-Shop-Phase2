package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.repository.RatingRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Ratings keyed by customer and product, so a new rating replaces the earlier one. */
public final class InMemoryRatingRepository implements RatingRepository {
    private final Map<String, Rating> ratings = new LinkedHashMap<>();

    @Override
    public List<Rating> findByProductId(String productId) {
        return ratings.values().stream()
                .filter(rating -> rating.productId().equals(productId))
                .toList();
    }

    @Override
    public void save(Rating rating) {
        Objects.requireNonNull(rating, "rating");
        ratings.put(rating.customerId() + ":" + rating.productId(), rating);
    }
}
