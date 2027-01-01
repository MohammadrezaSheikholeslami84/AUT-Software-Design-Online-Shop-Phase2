package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.Review;
import java.util.List;

/** Access to product reviews. Shared rules: see {@code package-info}. */
public interface ReviewRepository {
    /**
     * Used by: US32 listing a product's reviews.
     * Input: a product ID. Returns its reviews in creation order, or an empty list.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<Review> findByProductId(String productId);

    /**
     * Used by: US09 review count in product details.
     * Input: a product ID. Returns how many reviews it has (zero when none).
     * Throws DataAccessException when the count cannot complete.
     */
    long countByProductId(String productId);

    /**
     * Used by: US30 submitting a review.
     * Input: a non-null review. After it returns, findByProductId includes it.
     * Throws DataAccessException when the write fails.
     */
    void save(Review review);
}
