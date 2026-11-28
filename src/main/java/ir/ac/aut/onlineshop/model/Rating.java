package ir.ac.aut.onlineshop.model;

import java.time.Instant;

/** At most one rating per (customer, product); later submissions update it. */
public record Rating(String customerId, String productId, int score, Instant lastUpdatedAt) {
    public Rating {
        if (customerId == null || customerId.isBlank()
                || productId == null || productId.isBlank() || lastUpdatedAt == null) {
            throw new IllegalArgumentException("Rating customer and product are required");
        }
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
    }
}
