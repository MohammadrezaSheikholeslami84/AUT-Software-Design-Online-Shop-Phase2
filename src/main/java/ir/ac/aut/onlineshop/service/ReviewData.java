package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.Review;
import java.util.List;

/** Storage operations required by ReviewService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface ReviewData {
    List<Order> listOrders();
    List<Review> listReviews();
    void saveReview(Review value);
    void saveRating(Rating value);
}
