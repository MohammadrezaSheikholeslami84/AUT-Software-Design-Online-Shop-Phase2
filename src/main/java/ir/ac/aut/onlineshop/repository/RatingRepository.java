package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.Rating;
import java.util.List;

/** Access to product ratings, one per customer and product. Shared rules: see {@code package-info}. */
public interface RatingRepository {
    /**
     * Used by: US09/US11/US12 average rating of a product.
     * Input: a product ID. Returns its ratings, or an empty list.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<Rating> findByProductId(String productId);

    /**
     * Used by: US31 rating a product.
     * Input: a non-null rating. It replaces the same customer's earlier rating of the same
     * product. After it returns, findByProductId includes it. Throws DataAccessException on failure.
     */
    void save(Rating rating);
}
